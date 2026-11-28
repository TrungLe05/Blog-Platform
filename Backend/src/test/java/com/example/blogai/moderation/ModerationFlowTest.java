package com.example.blogai.moderation;

import com.example.blogai.ai.AIProviderService;
import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/admin-roadmap.md §3 with the model mocked: publishing triggers an async check, a BLOCK verdict
 * hides the story (auto-hide on here), readers' reports flag it, the author appeals, an admin decides.
 */
@SpringBootTest(properties = {
        "app.rate-limit.enabled=false",
        "app.moderation.enabled=true",
        "app.moderation.auto-hide=true",
        "app.moderation.reports-to-flag=2"
})
@AutoConfigureMockMvc
class ModerationFlowTest {

    private static final String PASSWORD = "Password123";
    private static final String BLOCK = "{\"verdict\":\"BLOCK\",\"categories\":[\"HATE\"],\"confidence\":0.95,"
            + "\"evidence\":\"bad words\",\"reason\":\"Hate speech\"}";
    private static final String OK = "{\"verdict\":\"OK\",\"categories\":[],\"confidence\":0.9,\"evidence\":\"\",\"reason\":\"Fine\"}";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired BlogRepository blogRepository;
    @MockitoBean AIProviderService aiProvider;
    private final ObjectMapper json = new ObjectMapper();

    private Session author;
    private Session reader;
    private Session reader2;
    private Session admin;

    record Session(String id, String token) {}

    @BeforeEach
    void setUp() throws Exception {
        when(aiProvider.model()).thenReturn("test-model");
        author = newUser("author");
        reader = newUser("reader");
        reader2 = newUser("reader2");
        admin = newUser("admin");
        var a = userRepository.findById(UUID.fromString(admin.id())).orElseThrow();
        a.setRole(UserRole.ADMIN);
        a.setTotpVerified(true);
        userRepository.save(a);
    }

    // ── helpers ─────────────────────────────────────────────────

    private MockHttpServletResponse call(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletResponse as(Session s, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return call(request.header("Authorization", "Bearer " + s.token()));
    }

    private JsonNode body(MockHttpServletResponse res) throws Exception {
        return json.readTree(res.getContentAsString());
    }

    private Session newUser(String name) throws Exception {
        String email = name + "-" + UUID.randomUUID() + "@test.local";
        MockHttpServletResponse reg = call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"" + PASSWORD + "\",\"fullName\":\"" + name + "\"}"));
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        String token = body(call(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")))
                .path("result").path("token").asText();
        return new Session(body(reg).path("result").path("id").asText(), token);
    }

    /** Draft through the API, a cover set directly (no S3 in tests), then published through the API. */
    private String publish(String title) throws Exception {
        MockHttpServletResponse draft = as(author, multipart("/blogs")
                .param("title", title).param("summary", "s").param("content", "<p>Some text</p>").param("tags", "java"));
        String id = body(draft).path("result").path("blogId").asText();
        var blog = blogRepository.findById(UUID.fromString(id)).orElseThrow();
        blog.setCoverImageUrl("https://example.invalid/cover.png");
        blogRepository.save(blog);
        assertThat(as(author, patch("/blogs/" + id + "/publish")).getStatus()).isEqualTo(200);
        return id;
    }

    private ModerationState waitForState(String blogId, ModerationState wanted) throws InterruptedException {
        ModerationState state = null;
        for (int i = 0; i < 100; i++) {
            state = blogRepository.findById(UUID.fromString(blogId)).orElseThrow().getModerationState();
            if (state == wanted) return state;
            Thread.sleep(100);
        }
        return state;
    }

    private static String report(String category) {
        return "{\"category\":\"" + category + "\",\"note\":\"looks wrong\"}";
    }

    // ── tests ───────────────────────────────────────────────────

    @Test
    void blockedStoryIsHiddenAndAnAdminCanRestoreIt() throws Exception {
        when(aiProvider.chat(eq("moderation"), anyString(), anyString())).thenReturn(BLOCK);
        String id = publish("Blocked story");

        assertThat(waitForState(id, ModerationState.HIDDEN)).isEqualTo(ModerationState.HIDDEN);

        // gone for readers, still there for the author with its state
        assertThat(as(reader, get("/blogs/" + id)).getStatus()).isEqualTo(404);
        assertThat(call(get("/blogs")).getContentAsString()).doesNotContain(id);
        JsonNode own = body(as(author, get("/blogs/" + id))).path("result");
        assertThat(own.path("moderationState").asText()).isEqualTo("HIDDEN");
        // readers never see the moderation state
        assertThat(body(as(reader, get("/blogs"))).toString()).doesNotContain("moderationState\":\"");

        // the author appeals once
        assertThat(as(author, post("/blogs/" + id + "/appeal").contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"It is a security tutorial\"}")).getStatus()).isEqualTo(200);
        assertThat(as(author, post("/blogs/" + id + "/appeal").contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"again\"}")).getStatus()).isEqualTo(409);

        // the admin sees the AI verdict and the appeal, and restores the story
        JsonNode review = body(as(admin, get("/admin/moderation/blogs/" + id))).path("result");
        assertThat(review.path("reports").findValuesAsText("source")).contains("AI", "APPEAL");
        JsonNode decided = body(as(admin, post("/admin/moderation/blogs/" + id + "/decision")
                .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CLEAR\",\"note\":\"Educational\"}"))).path("result");
        assertThat(decided.path("moderationState").asText()).isEqualTo("CLEARED");
        assertThat(decided.path("reports").findValuesAsText("status")).containsOnly("RESOLVED");
        assertThat(as(reader, get("/blogs/" + id)).getStatus()).isEqualTo(200);
    }

    @Test
    void cleanStoryStaysUpAndReadersReportsFlagIt() throws Exception {
        when(aiProvider.chat(eq("moderation"), anyString(), anyString())).thenReturn(OK);
        String id = publish("Clean story");
        assertThat(waitForState(id, ModerationState.NONE)).isEqualTo(ModerationState.NONE);

        assertThat(as(author, post("/blogs/" + id + "/report").contentType(MediaType.APPLICATION_JSON)
                .content(report("SPAM"))).getStatus()).isEqualTo(400);           // own story
        assertThat(as(reader, post("/blogs/" + id + "/report").contentType(MediaType.APPLICATION_JSON)
                .content(report("SPAM"))).getStatus()).isEqualTo(200);
        assertThat(as(reader, post("/blogs/" + id + "/report").contentType(MediaType.APPLICATION_JSON)
                .content(report("SPAM"))).getStatus()).isEqualTo(409);           // once per reader
        assertThat(as(reader2, post("/blogs/" + id + "/report").contentType(MediaType.APPLICATION_JSON)
                .content(report("HARASSMENT"))).getStatus()).isEqualTo(200);

        // two reports (the threshold here) put it in the queue; it stays visible
        assertThat(blogRepository.findById(UUID.fromString(id)).orElseThrow().getModerationState())
                .isEqualTo(ModerationState.FLAGGED);
        assertThat(as(reader, get("/blogs/" + id)).getStatus()).isEqualTo(200);
        JsonNode queue = body(as(admin, get("/admin/moderation/reports").param("source", "USER_REPORT"))).path("result").path("items");
        assertThat(queue.findValuesAsText("blogId")).contains(id);

        // hidden by the admin: readers lose it
        as(admin, post("/admin/moderation/blogs/" + id + "/decision")
                .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"HIDE\",\"note\":\"Spam\"}"));
        assertThat(as(reader, get("/blogs/" + id)).getStatus()).isEqualTo(404);
    }
}
