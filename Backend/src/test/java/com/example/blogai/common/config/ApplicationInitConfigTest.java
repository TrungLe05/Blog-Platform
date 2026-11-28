package com.example.blogai.common.config;

import com.example.blogai.admin.AdminAuditService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** The startup runner that creates the first ADMIN from ADMIN_EMAIL / ADMIN_PASSWORD (admin-roadmap §1.2). */
@SpringBootTest(properties = "app.rate-limit.enabled=false")
@AutoConfigureMockMvc
class ApplicationInitConfigTest {

    private static final String PASSWORD = "Bootstrap-Admin-2026";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AdminAuditService audit;
    @Autowired TransactionTemplate transactionTemplate;
    private final ObjectMapper json = new ObjectMapper();

    private ApplicationRunner runner(String email, String password) {
        return new ApplicationInitConfig().applicationRunner(
                userRepository, passwordEncoder, audit, transactionTemplate, email, password, "Bootstrap Admin");
    }

    private MockHttpServletResponse login(String email, String password) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")).andReturn().getResponse();
    }

    @Test
    void createsAVerifiedAdminThatCanSignInButStillNeedsTwoFactorForTheAdminArea() throws Exception {
        String email = "bootstrap-" + UUID.randomUUID() + "@test.local";
        runner("  " + email.toUpperCase() + " ", PASSWORD).run(null);

        var admin = userRepository.findByEmail(email).orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.isEmailVerified()).isTrue();

        // no confirmation email needed
        MockHttpServletResponse res = login(email, PASSWORD);
        assertThat(res.getStatus()).isEqualTo(200);
        String token = json.readTree(res.getContentAsString()).path("result").path("token").asText();

        MockHttpServletResponse stats = mvc.perform(get("/admin/stats").header("Authorization", "Bearer " + token))
                .andReturn().getResponse();
        assertThat(stats.getStatus()).isEqualTo(403);
        assertThat(json.readTree(stats.getContentAsString()).path("code").asInt()).isEqualTo(1009);

        // a second start does not touch the password
        runner(email, "Another-Password-2026").run(null);
        assertThat(login(email, PASSWORD).getStatus()).isEqualTo(200);
    }

    @Test
    void doesNothingWithoutConfigurationOrWithAShortPassword() throws Exception {
        long before = userRepository.count();
        runner("", PASSWORD).run(null);
        runner("short-" + UUID.randomUUID() + "@test.local", "short").run(null);
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void neverPromotesAnUnverifiedAccount() throws Exception {
        String email = "squatter-" + UUID.randomUUID() + "@test.local";
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"passwordHash\":\"Password123\",\"fullName\":\"Squatter\"}"));

        runner(email, PASSWORD).run(null);
        assertThat(userRepository.findByEmail(email).orElseThrow().getRole()).isEqualTo(UserRole.USER);

        // once the owner has confirmed the address, the next start promotes it
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        runner(email, PASSWORD).run(null);
        assertThat(userRepository.findByEmail(email).orElseThrow().getRole()).isEqualTo(UserRole.ADMIN);
    }
}
