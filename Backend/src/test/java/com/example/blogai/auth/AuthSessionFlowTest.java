package com.example.blogai.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Audit H-4 (401 instead of 302), H-5 (refresh token only in an httpOnly cookie for every
 * login path) and H-6 (logout revokes access + refresh tokens and clears the cookie).
 * Runs against the real security filter chain and database, like contextLoads.
 */
@SpringBootTest(properties = "app.rate-limit.enabled=false")
@AutoConfigureMockMvc
class AuthSessionFlowTest {

    private static final String PASSWORD = "Password123";

    @Autowired MockMvc mvc;
    @Autowired com.example.blogai.user.UserRepository userRepository;
    private final ObjectMapper json = new ObjectMapper();

    private String email;

    @BeforeEach
    void registerUser() throws Exception {
        email = "session-" + UUID.randomUUID() + "@test.local";
        MockHttpServletResponse res = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"passwordHash\":\"" + PASSWORD + "\",\"fullName\":\"Session\"}"))
                .andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        // stands in for opening the confirmation email (S-3, covered by Audit20261128FlowTest)
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
    }

    private MockHttpServletResponse login() throws Exception {
        return mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse();
    }

    private JsonNode body(MockHttpServletResponse res) throws Exception {
        return json.readTree(res.getContentAsString());
    }

    private static boolean absent(JsonNode node) {
        return node.isMissingNode() || node.isNull();
    }

    @Test
    void protectedEndpointsAnswer401JsonInsteadOfRedirect() throws Exception {
        // /blogs (the public feed) is open to visitors since docs/seo.md; /blogs/draft is the author's own list
        for (String path : new String[]{"/blogs/draft", "/auth/me"}) {
            MockHttpServletResponse res = mvc.perform(get(path)).andReturn().getResponse();

            assertThat(res.getStatus()).as(path).isEqualTo(401);
            assertThat(res.getHeader("Location")).as(path).isNull();
            assertThat(body(res).path("code").asInt()).as(path).isEqualTo(1002);
        }

        MockHttpServletResponse invalidToken = mvc.perform(get("/auth/me")
                .header("Authorization", "Bearer not.a.jwt")).andReturn().getResponse();
        assertThat(invalidToken.getStatus()).isEqualTo(401);
    }

    @Test
    void loginPutsRefreshTokenInHttpOnlyCookieOnly() throws Exception {
        MockHttpServletResponse res = login();

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(body(res).path("result").path("token").asText()).isNotBlank();
        assertThat(absent(body(res).path("result").path("refreshToken"))).isTrue();

        Cookie cookie = res.getCookie(RefreshTokenCookie.NAME);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getValue()).isNotBlank();
    }

    @Test
    void refreshRotatesCookieAndLogoutRevokesEverything() throws Exception {
        MockHttpServletResponse loginRes = login();
        String accessToken = body(loginRes).path("result").path("token").asText();
        Cookie firstRefresh = loginRes.getCookie(RefreshTokenCookie.NAME);

        // refresh with the cookie: new access token, rotated cookie, nothing in the body
        MockHttpServletResponse refreshRes = mvc.perform(post("/auth/refresh-token").cookie(firstRefresh))
                .andReturn().getResponse();
        assertThat(refreshRes.getStatus()).isEqualTo(200);
        assertThat(body(refreshRes).path("result").path("token").asText()).isNotBlank();
        assertThat(absent(body(refreshRes).path("result").path("refreshToken"))).isTrue();
        Cookie secondRefresh = refreshRes.getCookie(RefreshTokenCookie.NAME);
        assertThat(secondRefresh).isNotNull();
        assertThat(secondRefresh.getValue()).isNotEqualTo(firstRefresh.getValue());

        // the rotated-out refresh token can't be replayed
        assertThat(mvc.perform(post("/auth/refresh-token").cookie(firstRefresh))
                .andReturn().getResponse().getStatus()).isNotEqualTo(200);

        // logout succeeds and clears the cookie
        MockHttpServletResponse logoutRes = mvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .cookie(secondRefresh))
                .andReturn().getResponse();
        assertThat(logoutRes.getStatus()).isEqualTo(200);
        Cookie cleared = logoutRes.getCookie(RefreshTokenCookie.NAME);
        assertThat(cleared).isNotNull();
        assertThat(cleared.getMaxAge()).isZero();

        // both tokens are revoked server-side
        assertThat(mvc.perform(get("/auth/me").header("Authorization", "Bearer " + accessToken))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(post("/auth/refresh-token").cookie(secondRefresh))
                .andReturn().getResponse().getStatus()).isNotEqualTo(200);
    }

    @Test
    void logoutWithoutAnyTokenStillSucceeds() throws Exception {
        MockHttpServletResponse res = mvc.perform(post("/auth/logout")).andReturn().getResponse();

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getCookie(RefreshTokenCookie.NAME).getMaxAge()).isZero();
    }
}
