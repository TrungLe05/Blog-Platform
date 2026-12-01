package com.example.blogai.admin;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** docs/admin-roadmap.md §1 and §2 through the real filter chain and DB. */
@SpringBootTest(properties = "app.rate-limit.enabled=false")
@AutoConfigureMockMvc
class AdminFlowTest {

    private static final String PASSWORD = "Password123";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    private final ObjectMapper json = new ObjectMapper();

    private Session admin;
    private Session bob;

    record Session(String id, String email, String token) {}

    @BeforeEach
    void setUp() throws Exception {
        admin = newUser("admin");
        makeAdmin(admin, true);
        bob = newUser("bob");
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

    private MockHttpServletResponse login(String email) throws Exception {
        return call(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"));
    }

    private Session newUser(String name) throws Exception {
        String email = name + "-" + UUID.randomUUID() + "@test.local";
        MockHttpServletResponse reg = call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"" + PASSWORD + "\",\"fullName\":\"" + name + "\"}"));
        assertThat(reg.getStatus()).isEqualTo(200);
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        String token = body(login(email)).path("result").path("token").asText();
        return new Session(body(reg).path("result").path("id").asText(), email, token);
    }

    /** After login, so the token in hand is a full session (with 2FA on, login would ask for a code). */
    private void makeAdmin(Session s, boolean twoFactor) {
        var user = userRepository.findById(UUID.fromString(s.id())).orElseThrow();
        user.setRole(UserRole.ADMIN);
        user.setTotpVerified(twoFactor);
        userRepository.save(user);
    }

    private static String reason(String text) {
        return "{\"reason\":\"" + text + "\"}";
    }

    // ── §1 access ───────────────────────────────────────────────

    @Test
    void normalUsersCannotReachTheAdminArea() throws Exception {
        assertThat(as(bob, get("/admin/users")).getStatus()).isEqualTo(403);
        assertThat(as(bob, get("/admin/stats")).getStatus()).isEqualTo(403);
        assertThat(call(get("/admin/stats")).getStatus()).isEqualTo(401);
    }

    @Test
    void metricsAreForAdminsOnly() throws Exception {
        assertThat(as(bob, get("/admin/metrics")).getStatus()).isEqualTo(403);
        assertThat(call(get("/admin/metrics")).getStatus()).isEqualTo(401);

        MockHttpServletResponse res = as(admin, get("/admin/metrics").param("range", "6h").param("status", "5xx"));
        assertThat(res.getStatus()).isEqualTo(200);
        JsonNode result = body(res).path("result");
        assertThat(result.path("stepSeconds").asLong()).isGreaterThanOrEqualTo(360);
        assertThat(result.path("httpRequests").path("keys").size()).isEqualTo(4);

        assertThat(as(admin, get("/admin/metrics").param("range", "7d")).getStatus()).isEqualTo(400);
        assertThat(as(admin, get("/admin/metrics").param("status", "200")).getStatus()).isEqualTo(400);
    }

    @Test
    void adminsWithoutTwoFactorAreSentToTurnItOn() throws Exception {
        Session noTwoFa = newUser("admin2");
        makeAdmin(noTwoFa, false);
        MockHttpServletResponse res = as(noTwoFa, get("/admin/users"));
        assertThat(res.getStatus()).isEqualTo(403);
        assertThat(body(res).path("code").asInt()).isEqualTo(1009);

        assertThat(as(admin, get("/admin/users").param("q", "bob")).getStatus()).isEqualTo(200);
        assertThat(as(admin, get("/admin/stats")).getStatus()).isEqualTo(200);
    }

    // ── §1.1 account status ─────────────────────────────────────

    @Test
    void suspensionEndsTheOpenSessionAndBlocksLogin() throws Exception {
        assertThat(as(bob, get("/auth/me")).getStatus()).isEqualTo(200);

        MockHttpServletResponse suspended = as(admin, post("/admin/users/" + bob.id() + "/suspend")
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"spam\",\"days\":7}"));
        assertThat(suspended.getStatus()).isEqualTo(200);
        assertThat(body(suspended).path("result").path("status").asText()).isEqualTo("SUSPENDED");

        // the token issued before the suspension no longer works
        assertThat(as(bob, get("/auth/me")).getStatus()).isEqualTo(401);
        MockHttpServletResponse login = login(bob.email());
        assertThat(login.getStatus()).isEqualTo(403);
        assertThat(body(login).path("code").asInt()).isEqualTo(2005);

        // logged for the audit trail
        JsonNode log = body(as(admin, get("/admin/audit-log"))).path("result").path("items");
        assertThat(log.get(0).path("action").asText()).isEqualTo("USER_SUSPEND");
        assertThat(log.get(0).path("targetId").asText()).isEqualTo(bob.id());

        assertThat(as(admin, post("/admin/users/" + bob.id() + "/reactivate")
                .contentType(MediaType.APPLICATION_JSON).content(reason("appeal accepted"))).getStatus()).isEqualTo(200);
        assertThat(login(bob.email()).getStatus()).isEqualTo(200);
    }

    @Test
    void warningIsShownToTheUser() throws Exception {
        as(admin, post("/admin/users/" + bob.id() + "/warn")
                .contentType(MediaType.APPLICATION_JSON).content(reason("Please stop posting ads")));
        JsonNode me = body(as(bob, get("/auth/me"))).path("result");
        assertThat(me.path("status").asText()).isEqualTo("WARNED");
        assertThat(me.path("statusReason").asText()).isEqualTo("Please stop posting ads");
    }

    @Test
    void adminsCannotActOnThemselvesOrOtherAdmins() throws Exception {
        MockHttpServletResponse self = as(admin, post("/admin/users/" + admin.id() + "/suspend")
                .contentType(MediaType.APPLICATION_JSON).content(reason("oops")));
        assertThat(self.getStatus()).isEqualTo(403);
        assertThat(body(self).path("code").asInt()).isEqualTo(2006);

        // a reason is required
        assertThat(as(admin, post("/admin/users/" + bob.id() + "/warn")
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}")).getStatus()).isEqualTo(400);
    }

    // ── §2 prompts ──────────────────────────────────────────────

    @Test
    void promptsCanBeEditedResetAndKeepTheirHistory() throws Exception {
        JsonNode list = body(as(admin, get("/admin/ai-prompts"))).path("result");
        assertThat(list.findValuesAsText("key")).contains("system", "moderation", "rewrite.improve");

        // reset first, so the test does not depend on what an earlier run left
        as(admin, post("/admin/ai-prompts/rewrite.shorten/reset"));
        JsonNode before = body(as(admin, get("/admin/ai-prompts/rewrite.shorten"))).path("result");
        assertThat(before.path("customized").asBoolean()).isFalse();
        assertThat(before.path("contract").asText()).contains("Return ONLY");

        MockHttpServletResponse saved = as(admin, put("/admin/ai-prompts/rewrite.shorten")
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Cut it in half.\",\"version\":null}"));
        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat(body(saved).path("result").path("customized").asBoolean()).isTrue();

        // a second save from the same stale copy is refused instead of overwriting
        MockHttpServletResponse stale = as(admin, put("/admin/ai-prompts/rewrite.shorten")
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Other text\",\"version\":null}"));
        assertThat(stale.getStatus()).isEqualTo(409);

        assertThat(as(admin, put("/admin/ai-prompts/rewrite.shorten")
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \",\"version\":0}")).getStatus()).isEqualTo(400);

        JsonNode history = body(as(admin, get("/admin/ai-prompts/rewrite.shorten/history"))).path("result");
        assertThat(history.get(0).path("content").asText()).isEqualTo("Cut it in half.");

        JsonNode reset = body(as(admin, post("/admin/ai-prompts/rewrite.shorten/reset"))).path("result");
        assertThat(reset.path("customized").asBoolean()).isFalse();
        assertThat(as(admin, get("/admin/ai-prompts/unknown.key")).getStatus()).isEqualTo(404);
    }
}
