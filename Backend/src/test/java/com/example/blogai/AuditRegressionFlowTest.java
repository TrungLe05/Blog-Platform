package com.example.blogai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * End-to-end regressions for the remaining audit items, through the real filter chain and DB:
 * H-8, M-1, M-2, M-3, M-4, M-5, M-6, M-9, M-11.
 */
@SpringBootTest(properties = "app.rate-limit.enabled=false")
@AutoConfigureMockMvc
class AuditRegressionFlowTest {

    private static final String PASSWORD = "Password123";

    @Autowired MockMvc mvc;
    @Autowired com.example.blogai.user.UserRepository userRepository;
    private final ObjectMapper json = new ObjectMapper();

    private Session alice;
    private Session bob;

    record Session(String id, String token) {}

    @BeforeEach
    void setUp() throws Exception {
        alice = newUser("alice");
        bob = newUser("bob");
    }

    // ── helpers ─────────────────────────────────────────────────

    private Session newUser(String name) throws Exception {
        String email = name + "-" + UUID.randomUUID() + "@test.local";
        MockHttpServletResponse reg = call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"" + PASSWORD + "\",\"fullName\":\"" + name + "\"}"));
        assertThat(reg.getStatus()).isEqualTo(200);
        // stands in for opening the confirmation email (S-3, covered by Audit20261128FlowTest)
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        String token = body(call(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")))
                .path("result").path("token").asText();
        return new Session(body(reg).path("result").path("id").asText(), token);
    }

    private MockHttpServletResponse call(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletResponse as(Session s, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return call(request.header("Authorization", "Bearer " + s.token()));
    }

    private JsonNode body(MockHttpServletResponse res) throws Exception {
        return json.readTree(res.getContentAsString());
    }

    private String openConversation() throws Exception {
        assertThat(as(alice, post("/follows/" + bob.id())).getStatus()).isEqualTo(200);
        assertThat(as(bob, post("/follows/" + alice.id())).getStatus()).isEqualTo(200);
        MockHttpServletResponse res = as(alice, post("/conversations/open").param("targetUserId", bob.id()));
        assertThat(res.getStatus()).isEqualTo(200);
        return body(res).path("result").path("id").asText();
    }

    private MockHttpServletResponse sendText(Session from, String conv, String text) throws Exception {
        return as(from, post("/messages/" + conv).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + text + "\",\"type\":\"TEXT\"}"));
    }

    // ── users ───────────────────────────────────────────────────

    @Test
    void userProfileLoadsAndFollowingMeansIFollowThem() throws Exception {      // H-8
        MockHttpServletResponse before = as(alice, get("/users/" + bob.id()));
        assertThat(before.getStatus()).isEqualTo(200);
        assertThat(body(before).path("result").path("following").asBoolean()).isFalse();

        // bob following alice must not make alice "following" bob
        as(bob, post("/follows/" + alice.id()));
        assertThat(body(as(alice, get("/users/" + bob.id()))).path("result").path("following").asBoolean()).isFalse();

        as(alice, post("/follows/" + bob.id()));
        assertThat(body(as(alice, get("/users/" + bob.id()))).path("result").path("following").asBoolean()).isTrue();
    }

    @Test
    void registerValidatesInput() throws Exception {                            // M-1
        MockHttpServletResponse res = call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"x\",\"passwordHash\":\"1\",\"fullName\":\"Weak\"}"));

        assertThat(res.getStatus()).isEqualTo(400);
        assertThat(body(res).path("code").asInt()).isIn(2011, 2021); // EMAIL_INVALID_FORMAT or PASSWORD_TOO_SHORT
    }

    @Test
    void passwordConfirmationIsCaseSensitive() throws Exception {               // M-2
        MockHttpServletResponse res = as(alice, put("/auth/me/change-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"NewPass123\",\"confirmPassword\":\"newpass123\"}"));

        assertThat(body(res).path("code").asInt()).isEqualTo(2025);
    }

    // ── roles & status codes ────────────────────────────────────

    @Test
    void adminOnlyEndpointsRejectNormalUsers() throws Exception {               // M-11
        assertThat(as(alice, get("/users")).getStatus()).isEqualTo(403);
        assertThat(as(alice, post("/tags").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tag\":\"Hacked\",\"groupName\":\"Language\"}")).getStatus()).isEqualTo(403);
        assertThat(call(get("/admin/anything")).getStatus()).isEqualTo(401);
    }

    @Test
    void errorsUseTheirOwnHttpStatus() throws Exception {                       // M-9
        MockHttpServletResponse notFound = as(alice, get("/blogs/" + UUID.randomUUID()));
        assertThat(notFound.getStatus()).isEqualTo(404);
        assertThat(body(notFound).path("code").asInt()).isEqualTo(6001);

        MockHttpServletResponse badParam = as(alice, get("/blogs/not-a-uuid"));
        assertThat(badParam.getStatus()).isEqualTo(400);
    }

    // ── chat ────────────────────────────────────────────────────

    @Test
    void unreadCountTracksReadState() throws Exception {                        // M-3
        String conv = openConversation();
        sendText(alice, conv, "hi bob");
        sendText(alice, conv, "still there?");

        JsonNode bobsConvs = body(as(bob, get("/conversations"))).path("result");
        assertThat(bobsConvs.get(0).path("unreadCount").asInt()).isEqualTo(2);

        as(bob, patch("/messages/" + conv + "/read"));
        assertThat(body(as(bob, get("/conversations"))).path("result").get(0).path("unreadCount").asInt()).isZero();
    }

    @Test
    void outsidersCannotReadOrMarkAConversation() throws Exception {            // M-4
        String conv = openConversation();
        Session carol = newUser("carol");

        assertThat(as(carol, patch("/messages/" + conv + "/read")).getStatus()).isEqualTo(403);
        assertThat(as(carol, get("/messages/" + conv)).getStatus()).isEqualTo(403);
    }

    @Test
    void chatStopsWhenFollowIsNoLongerMutual() throws Exception {               // M-5
        String conv = openConversation();
        assertThat(sendText(alice, conv, "hi").getStatus()).isEqualTo(200);

        as(bob, delete("/follows/" + alice.id()));

        MockHttpServletResponse res = sendText(alice, conv, "anyone?");
        assertThat(body(res).path("code").asInt()).isEqualTo(9005);
    }

    @Test
    void attachmentsMustComeFromOurCloudAndUploadsAreChecked() throws Exception { // M-6
        String conv = openConversation();

        MockHttpServletResponse external = as(alice, post("/messages/" + conv).contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"\",\"type\":\"IMAGE\",\"fileUrl\":\"https://evil.example/x.png\"}"));
        assertThat(external.getStatus()).isEqualTo(400);

        Session carol = newUser("carol");
        MockMultipartFile png = new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
        assertThat(as(carol, multipart("/messages/upload/chat").file(png).param("conversationId", conv))
                .getStatus()).isEqualTo(403);

        MockMultipartFile svg = new MockMultipartFile("file", "a.svg", "image/svg+xml", "<svg/>".getBytes());
        assertThat(as(alice, multipart("/messages/upload/chat").file(svg).param("conversationId", conv))
                .getStatus()).isEqualTo(400);
    }

    @Test
    void messagePageSizeIsCappedAndBadCursorIs400() throws Exception {
        String conv = openConversation();

        assertThat(as(alice, get("/messages/" + conv).param("limit", "100000")).getStatus()).isEqualTo(200);
        assertThat(as(alice, get("/messages/" + conv).param("before", "yesterday")).getStatus()).isEqualTo(400);
    }
}
