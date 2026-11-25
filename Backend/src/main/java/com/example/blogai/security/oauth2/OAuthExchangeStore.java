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

    public record Entry(String accessToken, String refreshToken, Instant expiresAt) {}

    private static final long TTL_SECONDS = 30;
    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    public String create(String accessToken, String refreshToken) {
        String code = UUID.randomUUID().toString();
        store.put(code, new Entry(accessToken, refreshToken, Instant.now().plusSeconds(TTL_SECONDS)));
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

