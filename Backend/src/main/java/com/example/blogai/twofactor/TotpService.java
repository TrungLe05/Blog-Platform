package com.example.blogai.twofactor;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base32;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class TotpService {

    UserRepository userRepository;

    static final String ISSUER = "Codequill";

    public String generateSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        return new Base32().encodeToString(bytes).replace("=", "");
    }

    public String buildOtpAuthUri(String email, String secret) {
        return String.format(
                "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=6&period=30",
                ISSUER,
                URLEncoder.encode(email, StandardCharsets.UTF_8),
                secret,
                ISSUER
        );
    }

    public String generateQrBase64(String otpauthUri) {
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(otpauthUri, BarcodeFormat.QR_CODE, 300, 300);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            log.error("QR generation failed", e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    /**
     * Verifies a 6-digit code for the user's secret and consumes it: the matched time step is
     * stored, so the same code (or an older one) can't be replayed. Accepts ±1 step (±30s).
     */
    public boolean verifyAndConsume(User user, String inputCode) {
        if (user.getTotpSecret() == null || inputCode == null) return false;
        long step = matchStep(user.getTotpSecret(), inputCode.trim(), System.currentTimeMillis());
        if (step < 0) return false;
        Long lastUsed = user.getTotpLastUsedStep();
        if (lastUsed != null && step <= lastUsed) return false;
        user.setTotpLastUsedStep(step);
        userRepository.save(user);
        return true;
    }

    /** Time step whose code equals inputCode within ±1 step of nowMillis, or -1. */
    long matchStep(String secret, String inputCode, long nowMillis) {
        if (!inputCode.matches("[0-9]{6}")) return -1;
        long current = nowMillis / 1000L / 30;
        byte[] input = inputCode.getBytes(StandardCharsets.US_ASCII);
        for (long step = current - 1; step <= current + 1; step++) {
            try {
                byte[] expected = generateTotp(secret, step).getBytes(StandardCharsets.US_ASCII);
                if (MessageDigest.isEqual(expected, input)) return step;
            } catch (Exception ignored) {}
        }
        return -1;
    }

    /** Code for the given time step; package-visible for tests. */
    String codeAt(String secret, long nowMillis) throws Exception {
        return generateTotp(secret, nowMillis / 1000L / 30);
    }

    private String generateTotp(String secret, long timeStep) throws Exception {
        byte[] key  = new Base32().decode(secret.toUpperCase());
        byte[] data = ByteBuffer.allocate(8).putLong(timeStep).array();

        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(data);

        int offset = hash[hash.length - 1] & 0x0F;
        int otp = ((hash[offset]     & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                |  (hash[offset + 3] & 0xFF);

        return String.format("%06d", otp % 1_000_000);
    }
}
