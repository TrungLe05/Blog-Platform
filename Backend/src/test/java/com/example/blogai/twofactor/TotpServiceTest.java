package com.example.blogai.twofactor;

import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

/** Audit H-7: TOTP codes are single-use and only accepted within ±30s. */
@ExtendWith(MockitoExtension.class)
class TotpServiceTest {

    @Mock UserRepository userRepository;
    @InjectMocks TotpService totpService;

    String secret;
    User user;

    @BeforeEach
    void setUp() {
        secret = totpService.generateSecret();
        user = new User();
        user.setTotpSecret(secret);
    }

    @Test
    void currentCodeIsAcceptedOnceThenRejectedAsReplay() throws Exception {
        String code = totpService.codeAt(secret, System.currentTimeMillis());

        assertThat(totpService.verifyAndConsume(user, code)).isTrue();
        assertThat(user.getTotpLastUsedStep()).isNotNull();
        assertThat(totpService.verifyAndConsume(user, code)).isFalse();
    }

    @Test
    void windowIsPlusMinusOneStep() throws Exception {
        long now = 1_800_000_000_000L;
        String previous = totpService.codeAt(secret, now - 30_000);
        String next = totpService.codeAt(secret, now + 30_000);
        String twoStepsAhead = totpService.codeAt(secret, now + 60_000);
        String twoStepsBehind = totpService.codeAt(secret, now - 60_000);

        assertThat(totpService.matchStep(secret, previous, now)).isNotNegative();
        assertThat(totpService.matchStep(secret, next, now)).isNotNegative();
        assertThat(totpService.matchStep(secret, twoStepsAhead, now)).isNegative();
        assertThat(totpService.matchStep(secret, twoStepsBehind, now)).isNegative();
    }

    @Test
    void rejectsMalformedInput() {
        assertThat(totpService.verifyAndConsume(user, "12345")).isFalse();
        assertThat(totpService.verifyAndConsume(user, "abcdef")).isFalse();
        assertThat(totpService.verifyAndConsume(user, null)).isFalse();
        user.setTotpSecret(null);
        assertThat(totpService.verifyAndConsume(user, "123456")).isFalse();
    }
}
