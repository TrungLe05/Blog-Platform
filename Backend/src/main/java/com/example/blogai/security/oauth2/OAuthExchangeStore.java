package com.example.blogai.security.oauth2;

import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lưu tạm accessToken/refreshToken sau khi OAuth2 login thành công, gắn với
 * một "exchange code" ngẫu nhiên, dùng một lần, sống rất ngắn (30s).
 * Mục đích: backend KHÔNG redirect JWT thật qua URL (dễ lộ qua history,
 * server log, Referer header) — chỉ redirect mã tạm vô giá trị này,
 * JWT thật chỉ được trả qua response body khi frontend gọi API đổi mã.
 */
@Component
public class OAuthExchangeStore {

    /** Either accessToken+refreshToken, or only tempToken when the user still has to pass 2FA. */
    public record Entry(String accessToken, String refreshToken, String tempToken, Instant expiresAt) {
        public boolean requires2FA() { return tempToken != null; }
    }

    private static final long TTL_SECONDS = 30;
    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    public String create(String accessToken, String refreshToken) {
        return put(new Entry(accessToken, refreshToken, null, Instant.now().plusSeconds(TTL_SECONDS)));
    }

    public String createFor2FA(String tempToken) {
        return put(new Entry(null, null, tempToken, Instant.now().plusSeconds(TTL_SECONDS)));
    }

    private String put(Entry entry) {
        // drop expired codes that were never exchanged
        Instant now = Instant.now();
        store.values().removeIf(e -> e.expiresAt().isBefore(now));
        String code = UUID.randomUUID().toString();
        store.put(code, entry);
        return code;
    }

    /** Dùng một lần: đọc xong là xoá ngay, kể cả khi hết hạn. */
    public Entry consume(String code) {
        if (code == null) return null;
        Entry entry = store.remove(code);
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            return null;
        }
        return entry;
    }
}

