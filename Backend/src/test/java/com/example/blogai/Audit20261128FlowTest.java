package com.example.blogai;

import com.example.blogai.mail.MailSender;
import com.example.blogai.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Regressions for docs/audit-2026-11-28.md through the real filter chain and DB: S-1, S-2, S-3, M-4.
 * Rate limits are on here; every request that is not about them comes from its own fake IP.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Audit20261128FlowTest {

    private static final String PASSWORD = "Password123";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @MockitoBean MailSender mailSender;
    private final ObjectMapper json = new ObjectMapper();

    private Session alice;
    private Session bob;

    record Session(String id, String email, String token) {}

    @BeforeEach
    void setUp() throws Exception {
        alice = newVerifiedUser("alice");
        bob = newVerifiedUser("bob");
    }

    // ── helpers ─────────────────────────────────────────────────

    private static String randomIp() {
        UUID u = UUID.randomUUID();
        return "10." + (u.hashCode() & 0xff) + "." + ((u.hashCode() >> 8) & 0xff) + "." + ((u.hashCode() >> 16) & 0xff);
    }

    private MockHttpServletResponse call(AbstractMockHttpServletRequestBuilder<?> request, String ip) throws Exception {
        return mvc.perform(request.with(r -> { r.setRemoteAddr(ip); return r; })).andReturn().getResponse();
    }

    private MockHttpServletResponse call(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return call(request, randomIp());
    }

    private MockHttpServletResponse as(Session s, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return call(request.header("Authorization", "Bearer " + s.token()));
    }

    private JsonNode body(MockHttpServletResponse res) throws Exception {
        return json.readTree(res.getContentAsString());
    }

    private MockHttpServletResponse register(String email, String name, String ip) throws Exception {
        return call(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"" + PASSWORD + "\",\"fullName\":\"" + name + "\"}"), ip);
    }

    private MockHttpServletResponse login(String email, String password, String ip) throws Exception {
        return call(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"), ip);
    }

    private Session newVerifiedUser(String name) throws Exception {
        String email = name + "-" + UUID.randomUUID() + "@test.local";
        MockHttpServletResponse reg = register(email, name, randomIp());
        assertThat(reg.getStatus()).isEqualTo(200);
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        String token = body(login(email, PASSWORD, randomIp())).path("result").path("token").asText();
        return new Session(body(reg).path("result").path("id").asText(), email, token);
    }

    /** The token from the last confirmation email sent to {@code email}. */
    private String lastVerificationToken(String email) {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailSender, atLeastOnce()).send(eq(email), anyString(), text.capture(), anyString());
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(text.getValue());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    // ── S-1: no email of other people ──────────────────────────

    @Test
    void otherUsersAreShownWithoutEmailOrRole() throws Exception {                 // S-1
        JsonNode profile = body(as(alice, get("/users/" + bob.id()))).path("result");
        assertThat(profile.path("fullName").asText()).isEqualTo("bob");
        assertThat(profile.has("email")).isFalse();
        assertThat(profile.has("role")).isFalse();

        as(bob, post("/follows/" + alice.id()));
        JsonNode followers = body(as(alice, get("/follows/followers"))).path("result");
        assertThat(followers.size()).isEqualTo(1);
        assertThat(followers.get(0).has("email")).isFalse();

        JsonNode found = body(as(alice, get("/users/search").param("keyword", "bob"))).path("result").path("items");
        assertThat(found.size()).isPositive();
        found.forEach(u -> assertThat(u.has("email")).isFalse());

        // searching by someone's email no longer finds them
        JsonNode byEmail = body(as(alice, get("/users/search").param("keyword", bob.email()))).path("result").path("items");
        assertThat(byEmail.size()).isZero();

        // the signed-in user still sees their own email
        assertThat(body(as(alice, get("/auth/me"))).path("result").path("email").asText()).isEqualTo(alice.email());
    }

    @Test
    void blogAuthorsAreShownWithoutEmail() throws Exception {                      // S-1
        MockHttpServletResponse created = as(alice, multipart("/blogs")
                .param("title", "S-1 check").param("summary", "s").param("content", "<p>hello</p>").param("tags", "java"));
        assertThat(created.getStatus()).isEqualTo(200);
        JsonNode author = body(created).path("result").path("author");
        assertThat(author.path("id").asText()).isEqualTo(alice.id());
        assertThat(author.has("email")).isFalse();

        MockHttpServletResponse top = call(get("/blogs/4-viewest"));
        assertThat(top.getStatus()).isEqualTo(200);
        assertThat(top.getContentAsString()).doesNotContain("\"email\"");
    }

    // ── S-2: rate limits ───────────────────────────────────────

    @Test
    void repeatedFailedLoginsForOneEmailGet429() throws Exception {                // S-2
        for (int i = 0; i < 5; i++) {
            assertThat(login(alice.email(), "wrong-password", randomIp()).getStatus()).isEqualTo(401);
        }
        MockHttpServletResponse blocked = login(alice.email(), "wrong-password", randomIp());
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isNotBlank();
        assertThat(body(blocked).path("code").asInt()).isEqualTo(1006);
        // the right password is blocked too until the window ends
        assertThat(login(alice.email(), PASSWORD, randomIp()).getStatus()).isEqualTo(429);
    }

    @Test
    void manySignUpsFromOneIpGet429() throws Exception {                           // S-2
        String ip = randomIp();
        for (int i = 0; i < 5; i++) {
            assertThat(register("spam-" + UUID.randomUUID() + "@test.local", "spam", ip).getStatus()).isEqualTo(200);
        }
        assertThat(register("spam-" + UUID.randomUUID() + "@test.local", "spam", ip).getStatus()).isEqualTo(429);
    }

    // ── S-3: email verification ────────────────────────────────

    @Test
    void newAccountsMustConfirmTheirEmailBeforeLoggingIn() throws Exception {      // S-3
        String email = "new-" + UUID.randomUUID() + "@test.local";
        assertThat(register(email, "Newcomer", randomIp()).getStatus()).isEqualTo(200);

        MockHttpServletResponse before = login(email, PASSWORD, randomIp());
        assertThat(before.getStatus()).isEqualTo(403);
        assertThat(body(before).path("code").asInt()).isEqualTo(2013);

        // a wrong password still says INVALID_CREDENTIALS, so the check reveals nothing
        assertThat(login(email, "wrong-password", randomIp()).getStatus()).isEqualTo(401);

        String token = lastVerificationToken(email);
        MockHttpServletResponse verified = call(post("/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}"));
        assertThat(verified.getStatus()).isEqualTo(200);
        assertThat(login(email, PASSWORD, randomIp()).getStatus()).isEqualTo(200);

        // single use
        MockHttpServletResponse again = call(post("/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}"));
        assertThat(again.getStatus()).isEqualTo(400);
    }

    @Test
    void resendNeverRevealsWhetherAnEmailIsRegistered() throws Exception {         // S-3
        MockHttpServletResponse unknown = call(post("/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody-" + UUID.randomUUID() + "@test.local\"}"));
        MockHttpServletResponse verifiedUser = call(post("/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + alice.email() + "\"}"));
        assertThat(unknown.getStatus()).isEqualTo(200);
        assertThat(verifiedUser.getStatus()).isEqualTo(200);
        assertThat(unknown.getContentAsString()).isEqualTo(verifiedUser.getContentAsString());
    }

    // ── M-4: profile name ──────────────────────────────────────

    @Test
    void blankFullNameIsRejectedAndTheOldNameKept() throws Exception {             // M-4
        MockHttpServletResponse res = as(alice, multipart(HttpMethod.PUT, "/auth/me").param("fullName", "   "));
        assertThat(res.getStatus()).isEqualTo(400);
        assertThat(body(res).path("code").asInt()).isEqualTo(2015);
        assertThat(body(as(alice, get("/auth/me"))).path("result").path("fullName").asText()).isEqualTo("alice");

        MockHttpServletResponse renamed = as(alice, multipart(HttpMethod.PUT, "/auth/me").param("fullName", "  Alice Nguyen "));
        assertThat(renamed.getStatus()).isEqualTo(200);
        assertThat(body(renamed).path("result").path("fullName").asText()).isEqualTo("Alice Nguyen");
    }
}
