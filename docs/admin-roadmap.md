# Codequill: kế hoạch chức năng ADMIN (28/11/2026)

Mở rộng vai trò ADMIN sau đợt audit 28/11. Hiện ADMIN chỉ có hai quyền: `GET /users` (danh sách người dùng) và `POST /tags` (thêm tag có nhóm). File này mô tả bốn nhóm việc, cách làm đề xuất, và những điểm chủ dự án cần chốt trước khi code.

Nguyên tắc chung:

- **AI chỉ gợi ý và tạm giữ, con người quyết định.** Mọi hình phạt với tài khoản (cảnh báo, khoá) do ADMIN thực hiện.
- **ADMIN là tài khoản nhiều quyền nhất nên phải được bảo vệ nhất:** bắt buộc 2FA, mọi hành động đều được ghi lại.
- Chủ dự án chọn làm tất cả trên **một nhánh `feature/admin`** thay vì 5 nhánh ở mục 5. Trạng thái từng phần ở mục 7.

Ký hiệu: **[Cần chốt]** là quyết định của chủ dự án; phương án in đậm là phương án đề xuất, dùng làm mặc định nếu chưa chốt. Khi code, D-1…D-5 đều đang theo phương án đề xuất (mục 6); đổi được bằng cấu hình nếu chủ dự án chốt khác.

---

## 1. Nền tảng ADMIN (`feature/admin-foundation`)

Các mục sau đều dựa vào phần này.

### 1.1 Trạng thái tài khoản

- Migration: cột `users.status` (`ACTIVE` | `WARNED` | `SUSPENDED`), cùng `suspended_until` (null = khoá vô thời hạn) và `status_reason`.
- `ErrorCode.USER_BANNED` (403) và `USER_INACTIVE` đã có sẵn nhưng chưa nơi nào dùng.
- Phải chặn ở **mọi** đường vào, không chỉ lúc đăng nhập:
  - `AuthService.login`, `verifyLoginOtp`, `refreshToken` và `CustomOAuth2UserService`: từ chối tài khoản `SUSPENDED`.
  - `JwtAuthFilter` (REST) và `WebSocketAuthInterceptor` (STOMP): kiểm tra trạng thái khi nạp `User`. Nếu không, người bị khoá vẫn dùng được access token cũ tới khi hết hạn (tối đa 1 giờ).
  - Khi khoá: thu hồi phiên ngay, tức là thêm các token đang dùng vào blacklist, hoặc lưu `tokens_valid_after` và so với `iat` của JWT. Phương án sau đơn giản hơn vì không cần biết token nào đang tồn tại.
- `WARNED` không chặn gì; người dùng thấy thông báo cảnh báo kèm lý do.

### 1.2 Bảo vệ tài khoản ADMIN

- Tài khoản `ADMIN` chưa bật 2FA: mọi endpoint `/admin/**` trả 403 với mã riêng (ví dụ `ADMIN_2FA_REQUIRED`), frontend dẫn tới trang bật 2FA.
- Không có giao diện nâng quyền. ADMIN được tạo bằng SQL hoặc migration seed, ghi trong `docs/deploy-aws.md`.
- Không ai được tự khoá hay hạ quyền chính mình (tránh mất hết ADMIN).

### 1.3 Nhật ký hành động ADMIN

- Bảng `admin_audit_log`: `admin_id`, `action` (ví dụ `USER_SUSPEND`, `PROMPT_UPDATE`, `BLOG_HIDE`), `target_type`, `target_id`, `details` (JSONB: trước/sau), `created_at`.
- Ghi trong cùng transaction với hành động, để không có hành động nào thiếu nhật ký.
- Chỉ đọc; không có API sửa hay xoá.

### 1.4 Khung API và giao diện

- Backend: package mới `admin`, mọi endpoint dưới `/admin/**`. Đặt `@PreAuthorize("hasRole('ADMIN')")` ở **cấp class**, đồng thời khai báo `/admin/**` trong `SecurityConfig` là `hasRole('ADMIN')` (hai lớp).
- Frontend: feature `features/admin`, route `/admin` nằm sau một `AdminRoute` (kiểm tra `user.role === "ADMIN"`; backend vẫn là nơi quyết định). Trong menu avatar, chỉ ADMIN mới thấy mục "Admin".
- API đầu tiên: danh sách người dùng có phân trang và tìm kiếm (thay `GET /users` trả toàn bộ), xem chi tiết, cảnh báo, khoá, mở khoá, mỗi hành động kèm lý do.
- Người dùng bị cảnh báo hoặc khoá nhận thông báo qua `/queue/notifications` (loại mới `ACCOUNT_WARNED`), và thấy lý do khi đăng nhập.

---

## 2. System prompt do ADMIN chỉnh sửa (`feature/admin-ai-prompts`)

### 2.1 Hiện trạng

- `AIProviderService.SYSTEM_PROMPT` (giữ ngôn ngữ, M-6) và các prompt trong `AIService` (titles, summary, 7 kiểu rewrite, review-prepublish) đều viết cứng trong code.
- Muốn chỉnh giọng văn hay tiêu chí chấm điểm thì phải sửa code và deploy lại.

### 2.2 Tách mỗi prompt làm hai phần

| Phần | Ai sửa | Ví dụ |
|---|---|---|
| **Hướng dẫn** | ADMIN | Vai trò, giọng văn, tiêu chí chấm điểm, cách viết lại, quy tắc giữ ngôn ngữ |
| **Hợp đồng đầu ra** | Code, cố định | "Return ONLY a JSON array of 4 strings", khuôn JSON của review, giới hạn độ dài theo `fieldType` |

Lý do: `generate-titles` và `review-prepublish` parse JSON từ model. Nếu ADMIN lỡ sửa khuôn JSON, tính năng trả lỗi 500 cho mọi người dùng. Code luôn ghép: `system` + hướng dẫn (từ DB) + hợp đồng (từ code) + dữ liệu người dùng.

### 2.3 Lưu trữ

- Bảng `ai_prompts`: `key` (PK), `content`, `description` (giải thích cho ADMIN prompt này dùng ở đâu), `updated_by`, `updated_at`, `version`.
- Bảng `ai_prompt_history`: mỗi lần lưu ghi một bản (key, version, content, người sửa, thời điểm). Cho phép xem khác biệt và **khôi phục** bản cũ.
- Key dự kiến: `system`, `titles`, `summary`, `rewrite.improve`, `rewrite.shorten`, `rewrite.expand`, `rewrite.grammar`, `rewrite.tone.formal`, `rewrite.tone.casual`, `rewrite.tone.professional`, `review.prepublish`, và `moderation` (mục 3).
- Migration seed các prompt đang có trong code làm bản đầu. Code giữ bản mặc định để dùng khi một key bị thiếu trong DB, và có nút "Khôi phục mặc định".
- Chỉ lưu các prompt được phép sửa. Danh sách key cố định trong code (enum); ADMIN không tạo được key mới.

### 2.4 Đọc và cache

- `AiPromptService.get(key)`: cache trong bộ nhớ (một instance), xoá cache của key đó khi ADMIN lưu. Không truy vấn DB ở mỗi lần gọi AI.
- Kiểm tra khi lưu: không rỗng; tối đa khoảng 4000 ký tự; dùng optimistic locking theo `version` để hai ADMIN không ghi đè nhau.

### 2.5 Giao diện ADMIN

- Danh sách prompt, mô tả từng cái, ai sửa lần cuối và lúc nào.
- Trình sửa: phần hướng dẫn sửa được; phần hợp đồng đầu ra hiển thị chỉ đọc bên dưới để ADMIN biết code sẽ nối gì.
- **"Chạy thử"**: nhập văn bản mẫu, xem kết quả với bản đang sửa (chưa lưu) và với bản hiện tại. Gọi `POST /admin/ai-prompts/{key}/preview`, có rate limit riêng vì mỗi lần là một lượt gọi tính phí.
- Lịch sử phiên bản, so sánh và khôi phục. Mỗi lần lưu ghi vào `admin_audit_log`.

---

## 3. Kiểm duyệt nội dung bằng AI (`feature/content-moderation`)

### 3.1 Không tự train model

Tự train cần hàng nghìn mẫu vi phạm tiếng Việt đã gán nhãn, GPU và một bộ đánh giá. Với quy mô đồ án thì không khả thi, và khó tốt hơn model có sẵn. Dùng model đã huấn luyện sẵn, gọi qua API.

**[Cần chốt] Model kiểm duyệt:**

- **(a) LLM đang dùng (OpenRouter), với prompt kiểm duyệt trả JSON.** Hiểu tiếng Việt tốt, không thêm nhà cung cấp, và prompt nằm trong `ai_prompts` (key `moderation`) nên ADMIN tinh chỉnh được. ← đề xuất
- (b) Model chuyên kiểm duyệt (Llama Guard, OpenAI moderation…). Chưa kiểm chứng chất lượng với tiếng Việt; chỉ chọn nếu thắng (a) trên bộ mẫu ở 3.6.

Đầu ra mong muốn (phần hợp đồng cố định trong code):

```json
{
  "verdict": "OK | REVIEW | BLOCK",
  "categories": ["HATE", "HARASSMENT", "SEXUAL", "VIOLENCE", "SELF_HARM", "ILLEGAL", "SPAM", "PERSONAL_DATA"],
  "confidence": 0.0,
  "evidence": "đoạn trích ngắn gây vi phạm",
  "reason": "một câu giải thích, cùng ngôn ngữ với bài"
}
```

### 3.2 Rủi ro báo nhầm trên blog kỹ thuật

Bài IT thường chứa "exploit", "kill process", "SQL injection", "attack", "payload", mã độc dùng để minh hoạ… Prompt phải nêu rõ bối cảnh là nền tảng blog lập trình: hướng dẫn bảo mật mang tính giáo dục **không** phải vi phạm. Đây là lý do chính để AI không được tự phạt tài khoản.

### 3.3 Khi nào kiểm duyệt

- Khi publish, và khi sửa một bài đã publish. Bản nháp không kiểm duyệt.
- Chạy **bất đồng bộ** sau commit (`@Async`, giống `AsyncConversationService`), để nút Publish không phải chờ AI.
- Bỏ qua nếu nội dung không đổi kể từ lần kiểm duyệt trước (so SHA-256 của tiêu đề, tóm tắt và nội dung đã làm sạch).
- Lỗi gọi AI: bài vẫn publish, nhưng đánh dấu `PENDING` để chạy lại (job định kỳ), không chặn người viết.
- Ảnh trong bài: chưa kiểm duyệt ở giai đoạn này (cần model nhìn được ảnh); ghi lại là việc sau.

### 3.4 AI được làm gì

**[Cần chốt] Hành động tự động:**

| Kết quả AI | Hành động tự động (đề xuất) | Sau đó |
|---|---|---|
| `OK` | Không làm gì | — |
| `REVIEW` | Bài vẫn hiện; vào hàng đợi ADMIN | ADMIN giữ nguyên, ẩn, hoặc cảnh báo tác giả |
| `BLOCK` và `confidence` ≥ ngưỡng (ví dụ 0.85) | **Ẩn bài** (chỉ tác giả và ADMIN thấy), báo cho tác giả kèm lý do | ADMIN duyệt lại: khôi phục, hoặc giữ ẩn và xử lý tài khoản |

- **Đề xuất: AI chỉ được ẩn bài, không bao giờ cảnh báo hay khoá tài khoản.** Phương án thay thế (tự khoá khi một tài khoản có nhiều bài `BLOCK`) có rủi ro khoá nhầm người viết bài bảo mật.
- Ngưỡng và bật/tắt tự ẩn là cấu hình (`app.moderation.*`), để có thể chạy chế độ "chỉ gắn cờ" vài tuần đầu và đo tỉ lệ báo nhầm trước khi cho phép tự ẩn.

### 3.5 Dữ liệu

- `blogs.moderation_state` (`NONE` | `PENDING` | `FLAGGED` | `HIDDEN` | `CLEARED`). Tách khỏi `blog_status` (DRAFT/PUBLISHED), vì một bài có thể vừa đã publish vừa đang bị xem xét.
  - Mọi truy vấn công khai (`findByStatus…`, explore, related, 4-viewest, bài theo user, tìm kiếm) phải loại `HIDDEN`. Khi làm, liệt kê và kiểm tra từng query trong `BlogRepository`, kèm test.
- `moderation_reports`: `blog_id`, `content_hash`, `source` (`AI` | `USER_REPORT`), `verdict`, `categories`, `confidence`, `evidence`, `reason`, `model`, `prompt_version`, `reporter_id` (với báo cáo của người dùng), `status` (`OPEN` | `RESOLVED`), `resolved_by`, `resolution`, `created_at`.
- **Báo cáo từ người dùng:** nút "Báo cáo bài viết" (chọn lý do và ghi chú), mỗi người một lần cho mỗi bài, có rate limit. Bổ sung cho AI và bắt những gì AI bỏ sót.
- Tác giả bị ẩn bài thấy lý do và có nút **khiếu nại**; khiếu nại mở lại báo cáo trong hàng đợi ADMIN.

### 3.6 Đo trước khi bật

- Bộ mẫu khoảng 30–50 đoạn tiếng Việt và tiếng Anh (`Backend/src/test/resources/moderation/`): bài kỹ thuật sạch (gồm bài bảo mật), spam, quấy rối, thù ghét, lộ thông tin cá nhân…
- Một lệnh chạy bộ mẫu qua prompt hiện tại (gọi API thật, không chạy trong CI) và in tỉ lệ đúng, báo nhầm, bỏ sót. Chạy lại mỗi lần ADMIN sửa prompt `moderation`.

### 3.7 Tin nhắn chat

**[Cần chốt]** Tin nhắn là riêng tư. **Đề xuất: không quét tự động**; chỉ thêm nút báo cáo một tin nhắn. ADMIN chỉ thấy tin nhắn bị báo cáo (và vài tin xung quanh làm ngữ cảnh), không đọc được hội thoại tuỳ ý.

---

## 4. Dashboard ADMIN và metrics hệ thống

Có hai thứ khác nhau, làm ở hai nhánh.

### 4.1 Dashboard nghiệp vụ trong app (`feature/admin-dashboard`)

Trang `/admin`:

- **Tổng quan:** người dùng mới, bài mới publish, số báo cáo đang mở, số bài bị ẩn, lượt gọi AI (theo ngày và tuần).
- **Hàng đợi kiểm duyệt:** báo cáo mở, sắp theo mức độ; xem bài và đoạn vi phạm; hành động: giữ nguyên, ẩn hoặc khôi phục bài, cảnh báo hoặc khoá tác giả (mỗi hành động kèm lý do).
- **Người dùng** (mục 1.4), **Prompt AI** (mục 2.5), **Nhật ký ADMIN** (mục 1.3).
- Liên kết sang Grafana cho số liệu hệ thống. *(Cập nhật 2026-12-01: chủ dự án đổi ý, tab Metrics vẽ lại các panel của Grafana ngay trong app, xem §4.3; Grafana vẫn giữ nguyên.)*

Số liệu nghiệp vụ lấy bằng truy vấn đếm trên DB (có index theo `created_at`), không cần Prometheus.

### 4.2 Metrics hệ thống (`feature/observability`)

- Backend: thêm `micrometer-registry-prometheus`; mở `/actuator/prometheus`.
  - **Không public:** không thêm vào `PUBLIC_ENDPOINTS`, chặn `/api/v1/actuator/*` (trừ `health`) ở Caddy. Prometheus lấy metrics qua mạng Docker nội bộ (`backend:8080`).
- Metrics có sẵn: HTTP (latency, mã lỗi theo endpoint), JVM (heap, GC, thread), HikariCP (kết nối DB), Tomcat.
- Metrics tự thêm (Micrometer):
  - `ai_requests` (timer, theo loại và kết quả), lỗi khi gọi OpenRouter;
  - `moderation_verdicts` (counter theo verdict);
  - `auth_rate_limited` (counter theo loại: login, register, resend);
  - `auth_logins` (counter theo kết quả và provider);
  - `ws_sessions` (gauge, số kết nối STOMP).
- Dashboard Grafana lưu dưới dạng file JSON trong repo (`deploy/grafana/`), để dựng lại được.
- Cảnh báo cơ bản: tỉ lệ 5xx cao, health DOWN, lỗi AI tăng đột biến, heap gần đầy.
- Grafana phải có đăng nhập; không mở công khai không có mật khẩu.

**[Cần chốt] Chỗ chạy Prometheus và Grafana.** EC2 hiện là t3.small (2 GiB RAM), đang chạy JVM và Caddy; Prometheus và Grafana thêm khoảng vài trăm MB.

- **(a) Grafana Cloud (gói miễn phí):** server chỉ chạy một agent nhỏ (Grafana Alloy) đẩy metrics lên; không tốn thêm RAM đáng kể, không phải tự bảo vệ Grafana. ← đề xuất
- (b) Tự host trong `docker-compose.prod.yml`: nâng EC2 lên t3.medium (theo bảng chi phí trong `deploy-aws.md`, phần EC2 tăng khoảng gấp đôi); Grafana đặt sau Caddy ở một subdomain có đăng nhập, hoặc chỉ truy cập qua SSH tunnel.

Số liệu RDS (CPU, kết nối, dung lượng) xem ở CloudWatch; Grafana đọc được nguồn này nếu cần.

### 4.3 Tab Metrics trong app (`feature/admin-metrics-charts`)

Để xem số liệu hệ thống mà không phải mở Grafana, `/admin?tab=metrics` vẽ lại các panel của `deploy/grafana/codequill-dashboard.json` từ chính `MeterRegistry` mà `/actuator/prometheus` xuất ra. Alloy và Grafana Cloud không đổi.

- **Backend, package `metrics`:** `MetricsRecorder` (`@Scheduled`, mỗi `app.metrics.sample-interval`, mặc định 30 s) lưu phần chênh lệch so với lần lấy mẫu trước: timer `http.server.requests` và `codequill.ai.requests` theo từng bộ tag (kèm histogram rút gọn còn 13 mốc để tính p50/p95/p99), các counter `codequill.*`, và gauge (heap, CPU, HikariCP, WebSocket, thread). Dữ liệu nằm trong RAM, giữ `app.metrics.retention` (24 h) và mất khi khởi động lại; lịch sử dài vẫn ở Grafana.
- `MetricsQueryService` gom mẫu theo bước (~60 điểm mỗi chart), tính rate và quantile giống `rate()`/`histogram_quantile` của PromQL.
- `GET /admin/metrics?range=15m|1h|3h|6h|12h|24h&uri=&method=&status=2xx…5xx&includeInternal=&feature=` (`AdminMetricsController`, cùng ba lớp bảo vệ của `/admin/**`). `/actuator/**` bị loại khỏi số liệu HTTP trừ khi `includeInternal=true`.
- **Frontend:** `features/admin/views/MetricsView` + `components/MetricsLineChart` (SVG tự vẽ, không thêm thư viện; màu series là token `--viz-1…6` trong `index.css`). Bộ lọc nằm trên URL: khoảng thời gian, nhóm mã trạng thái, endpoint, method, tính năng AI, kèm `/actuator`, tự làm mới (tắt/30 s/1 phút/5 phút). Bấm một dòng ở bảng Endpoints hoặc bảng AI để lọc theo nó; legend bật/tắt từng series; nút Table hiện số liệu dạng bảng.

---

## 5. Thứ tự thực hiện

| # | Nhánh | Mục | Phụ thuộc | Độ lớn |
|---|---|---|---|---|
| 1 | `feature/admin-foundation` | 1.1–1.4 | — | Vừa |
| 2 | `feature/admin-ai-prompts` | 2 | #1 (nhật ký, khung `/admin`) | Vừa |
| 3 | `feature/content-moderation` | 3 | #1, #2 (prompt `moderation`) | Lớn |
| 4 | `feature/observability` | 4.2 | — (làm song song được với #1–#3) | Nhỏ–vừa |
| 5 | `feature/admin-dashboard` | 4.1 | #1, #3 | Vừa |

Mỗi nhánh có test backend: MockMvc cho phân quyền `/admin/**` (USER bị 403, ADMIN chưa bật 2FA bị chặn), cho việc khoá có hiệu lực ngay với token cũ, cho việc bài `HIDDEN` không xuất hiện ở các API công khai. Cập nhật `CLAUDE.md` khi xong mỗi nhánh.

## 6. Quyết định cần chốt

| # | Câu hỏi | Đề xuất |
|---|---|---|
| D-1 | AI được tự động làm gì? | Chỉ ẩn bài khi `BLOCK` với độ tin cậy cao; mọi xử lý tài khoản do ADMIN |
| D-2 | Model kiểm duyệt | LLM hiện có qua OpenRouter + prompt `moderation`; so với model chuyên dụng trên bộ mẫu |
| D-3 | Prometheus/Grafana chạy ở đâu? | Grafana Cloud (gói miễn phí) + agent trên EC2 |
| D-4 | Có quét tin nhắn chat không? | Không; chỉ xử lý tin nhắn bị báo cáo |
| D-5 | Vài tuần đầu có cho tự ẩn bài không? | Không; chạy chế độ "chỉ gắn cờ" để đo báo nhầm trước |

Cấu hình tương ứng: D-1 và D-5 là `app.moderation.auto-hide` (`MODERATION_AUTO_HIDE`, mặc định `false`) và `app.moderation.hide-threshold` (0.85); D-2 là `openrouter.model` và prompt `moderation`; D-3 là service `alloy` (profile `metrics`) trong `deploy/docker-compose.prod.yml`.

## 7. Trạng thái (nhánh `feature/admin`)

| Phần | Đã làm | Khác kế hoạch / chưa làm |
|---|---|---|
| 1.1 Trạng thái tài khoản | `users.status`, `status_reason`, `suspended_until`, `tokens_valid_after` (V27). `user.AccountAccess` chặn ở login, verify-otp, refresh, OAuth2, `JwtAuthFilter`, STOMP CONNECT. Khoá thì token cũ chết ngay. Thông báo `ACCOUNT_WARNED`/`ACCOUNT_SUSPENDED`; `/auth/me` trả `status`, `statusReason` | Kết nối STOMP **đang mở** không bị cắt; chỉ bị từ chối khi kết nối lại |
| 1.2 Bảo vệ ADMIN | `/admin/**`: `hasRole('ADMIN')` ở `SecurityConfig` + `@PreAuthorize` ở từng controller + `AdminAccessInterceptor` (chưa bật 2FA → `ADMIN_2FA_REQUIRED`). Không tự khoá mình, không khoá ADMIN khác. ADMIN đầu tiên do `ApplicationInitConfig` tạo lúc khởi động từ `ADMIN_EMAIL`/`ADMIN_PASSWORD` (bỏ qua xác minh email, không đổi mật khẩu tài khoản đã có, chỉ nâng tài khoản đã xác minh); ADMIN khác thêm bằng SQL (`docs/deploy-aws.md`) | — |
| 1.3 Nhật ký | `admin_audit_log`, ghi trong cùng transaction (`Propagation.MANDATORY`), chỉ đọc | — |
| 1.4 Giao diện | Trang `/admin` (Overview, Moderation, Users, AI prompts, Audit log), `AdminRoute`, mục "Admin" trong menu avatar, banner cảnh báo ở dashboard | — |
| 2 Prompt | `AiPromptKey` (12 key), `ai_prompts` + `ai_prompt_history` (V28), cache, optimistic lock, khôi phục, "Chạy thử" (rate limit 30/giờ) | Không seed bằng migration: bản mặc định nằm trong code, DB chỉ lưu bản ADMIN sửa; "Reset" là xoá bản sửa |
| 3 Kiểm duyệt | `blogs.moderation_state`, `moderation_reports` (V29). Kiểm tra bất đồng bộ sau commit khi publish/sửa bài đã publish, bỏ qua nếu nội dung không đổi, thử lại mỗi 10 phút nếu lỗi. Mọi truy vấn công khai bỏ bài `HIDDEN`. Báo cáo của người đọc (3 báo cáo → `FLAGGED`), khiếu nại của tác giả, quyết định của ADMIN (giữ/ẩn/khôi phục) | **Chưa có** bộ mẫu và lệnh đo ở 3.6, nên `auto-hide` phải để tắt cho tới khi đo. **Chưa có** báo cáo tin nhắn chat (3.7). Ảnh trong bài chưa được kiểm duyệt |
| 4.1 Dashboard | `GET /admin/stats` (số liệu + 14 ngày đăng ký/đăng bài), tab Overview, link Grafana (`GRAFANA_URL`) | — |
| 4.3 Tab Metrics | `metrics.MetricsRecorder` lấy mẫu registry mỗi 30 s (giữ 24 h trong RAM), `GET /admin/metrics` có bộ lọc, tab Metrics với chart và bảng endpoint/AI | Dữ liệu mất khi khởi động lại; nhiều instance backend thì mỗi instance chỉ thấy số liệu của mình |
| 4.2 Metrics | `micrometer-registry-prometheus`, `/actuator/prometheus` (Caddy trả 404 từ Internet). Metric riêng: `codequill_ai_requests_seconds`, `codequill_moderation_verdicts_total`, `codequill_rate_limited_total`, `codequill_auth_logins_total`, `codequill_ws_sessions`. Alloy đẩy lên Grafana Cloud; dashboard `deploy/grafana/codequill-dashboard.json` | Chưa có cảnh báo (alert rules) trong Grafana; tạo trên Grafana Cloud sau khi có dữ liệu |

Test: `admin.AdminFlowTest` (phân quyền, 2FA, khoá cắt phiên, cảnh báo, prompt) và `moderation.ModerationFlowTest` (model được mock: ẩn, khiếu nại, khôi phục, báo cáo, gắn cờ). Surefire tắt kiểm duyệt cho các test khác (`app.moderation.enabled=false`) để không gọi OpenRouter.

Ghi nhận khi thử trên máy dev (UTC+7): `created_at` của các bản ghi do backend ghi lệch sớm 7 giờ so với giờ Postgres, kể cả bảng `users` có từ trước nhánh này, nhưng không phải bản ghi nào cũng lệch. Production chạy UTC nên có thể không bị; cần kiểm tra riêng vì nó ảnh hưởng thời gian hiển thị và số liệu theo ngày.
