package com.example.blogai.seo;

import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Search engines read stories without signing in (docs/seo.md): public GETs, nothing private
 * opened by accident, and a sitemap with exactly the public stories.
 */
@SpringBootTest(properties = {"app.rate-limit.enabled=false", "app.frontend-url=https://codequill.example"})
@AutoConfigureMockMvc
class SeoFlowTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired BlogRepository blogRepository;
    private final ObjectMapper json = new ObjectMapper();

    private MockHttpServletResponse call(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private String token() throws Exception {
        String email = "seo-" + UUID.randomUUID() + "@test.local";
        call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"Password123\",\"fullName\":\"Seo\"}"));
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        return json.readTree(call(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}")).getContentAsString())
                .path("result").path("token").asText();
    }

    private String draft(String token, String title) throws Exception {
        MockHttpServletResponse res = call(multipart("/blogs").header("Authorization", "Bearer " + token)
                .param("title", title).param("summary", "s").param("content", "<p>text</p>").param("tags", "java"));
        return json.readTree(res.getContentAsString()).path("result").path("blogId").asText();
    }

    private String published(String token, String title) throws Exception {
        String id = draft(token, title);
        var blog = blogRepository.findById(UUID.fromString(id)).orElseThrow();
        blog.setCoverImageUrl("https://example.invalid/cover.png"); // no S3 in tests
        blogRepository.save(blog);
        call(patch("/blogs/" + id + "/publish").header("Authorization", "Bearer " + token));
        return id;
    }

    @Test
    void visitorsCanReadPublicStoriesButNothingPrivate() throws Exception {
        String token = token();
        String publicId = published(token, "Public story");
        String draftId = draft(token, "Draft story");

        assertThat(call(get("/blogs")).getStatus()).isEqualTo(200);
        MockHttpServletResponse story = call(get("/blogs/" + publicId));
        assertThat(story.getStatus()).isEqualTo(200);
        JsonNode result = json.readTree(story.getContentAsString()).path("result");
        assertThat(result.path("title").asText()).isEqualTo("Public story");
        assertThat(result.path("publishedAt").asText()).isNotBlank();
        assertThat(result.path("likedByCurrentUser").asBoolean()).isFalse();

        assertThat(call(get("/blogs/" + draftId)).getStatus()).isEqualTo(404);
        assertThat(call(get("/tags")).getStatus()).isEqualTo(200);

        // still private
        assertThat(call(get("/blogs/draft")).getStatus()).isEqualTo(401);
        assertThat(call(get("/blogs/author")).getStatus()).isEqualTo(401);
        assertThat(call(post("/blogs/" + publicId + "/view")).getStatus()).isEqualTo(401);
        assertThat(call(post("/blogs/" + publicId + "/like")).getStatus()).isEqualTo(401);
        assertThat(call(get("/tags/suggest").param("q", "ja")).getStatus()).isEqualTo(401);
    }

    @Test
    void sitemapListsExactlyThePublicStories() throws Exception {
        String token = token();
        String publicId = published(token, "In the sitemap");
        String draftId = draft(token, "Not in the sitemap");
        String hiddenId = published(token, "Hidden story");
        var hidden = blogRepository.findById(UUID.fromString(hiddenId)).orElseThrow();
        hidden.setModerationState(ModerationState.HIDDEN);
        blogRepository.save(hidden);

        MockHttpServletResponse res = call(get("/seo/sitemap.xml"));
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getContentType()).startsWith("application/xml");
        String xml = res.getContentAsString();
        assertThat(xml).contains("<loc>https://codequill.example/</loc>", "<loc>https://codequill.example/explore</loc>",
                "<loc>https://codequill.example/blog/" + publicId + "</loc>");
        assertThat(xml).doesNotContain(draftId, hiddenId);

        String robots = call(get("/seo/robots.txt")).getContentAsString();
        assertThat(robots).contains("Sitemap: https://codequill.example/sitemap.xml", "Disallow: /admin");
    }
}
