# BlogAI — Project Context for AI Agents

> **Mục đích file này**: Cung cấp đủ context để AI agent hiểu toàn bộ project trong một lần đọc duy nhất, tránh phải quét từng file.

---

## 1. Tổng quan (30 giây)

| Thuộc tính | Giá trị |
|---|---|
| **Tên project** | BlogAI |
| **Loại** | REST API Backend + WebSocket |
| **Ngôn ngữ** | Java 21 (viết bằng Java, Kotlin chỉ là compile-time support) |
| **Framework** | Spring Boot **4.0.3** |
| **Database** | PostgreSQL 16 |
| **Migration** | Flyway |
| **Base URL** | `http://localhost:8081/api/v1` |
| **Swagger UI** | `http://localhost:8081/swagger-ui` |
| **API Docs** | `http://localhost:8081/api/v1/v3/api-docs` |

**Mô tả**: Nền tảng blog tích hợp AI. Người dùng có thể viết blog, đăng ký/login (local + OAuth2), nhắn tin realtime, follow nhau, và dùng AI để tạo tiêu đề/tóm tắt bài viết.

---

## 2. Tech Stack chi tiết

### Core
- **Spring Boot 4.0.3** — `spring-boot-starter-webmvc` + `spring-boot-starter-webflux`
- **Spring Security** — JWT + OAuth2 (Google, GitHub)
- **Spring Data JPA** + Hibernate (PostgreSQL dialect)
- **Spring WebSocket** (STOMP over SockJS)

### Thư viện quan trọng
| Thư viện | Version | Mục đích |
|---|---|---|
| JJWT | 0.12.6 | Tạo/validate JWT |
| Nimbus JOSE JWT | 10.0.2 | JWT decoder cho Spring Security |
| MapStruct | 1.6.2 | Entity ↔ DTO mapping |
| Lombok | latest | Boilerplate reduction |
| Flyway | Boot 4 starter | DB migrations |
| Cloudinary | 1.36.0 | File/image upload (avatar, chat files) |
| OkHttp | 4.12.0 | Gọi OpenRouter AI API |
| Jsoup | 1.17.2 | HTML parsing |
| SpringDoc OpenAPI | 3.0.1 | Swagger docs |
| Google GenAI | 1.0.0 | (import nhưng OpenRouter đang dùng chính) |
| ZXing | 3.5.3 | QR code cho 2FA TOTP |
| commons-codec | latest | Base32 encode cho TOTP secret |

### AI Provider
- **OpenRouter** → model `deepseek/deepseek-v4-flash`
- HTTP gọi trực tiếp qua OkHttp, không dùng SDK
- API Key: biến môi trường `OPENROUTER_API_KEY`

---

## 3. Package Structure

```
src/main/java/com/example/BlogAI/
├── BlogAiApplication.java          # Entry point
├── Config/
│   ├── SecurityConfig.java         # Spring Security, JWT decoder, BCrypt
│   ├── CorsConfig.java             # CORS configuration
│   ├── JwtAuthFilter.java          # Custom JWT filter (trước UsernamePasswordAuthFilter)
│   ├── WebSocketConfig.java        # STOMP broker config
│   ├── WebSocketAuthInterceptor.java # JWT auth cho WS handshake
│   ├── CloudinaryConfig.java       # Cloudinary bean
│   └── SwaggerConfig.java          # Springdoc config
├── Controller/
│   ├── AuthController.java         # /auth/**
│   ├── BlogController.java         # /blogs/**
│   ├── UserController.java         # /users/**
│   ├── FollowController.java       # /follows/**
│   ├── ConversationController.java # /conversations/**
│   ├── MessageController.java      # /messages/**
│   ├── TagController.java          # /tags/**
│   ├── AIController.java           # /ai/**
│   ├── TwoFactorController.java    # /2fa/**
│   └── TypingController.java       # WS @MessageMapping /typing
├── Service/
│   ├── AuthService.java
│   ├── JwtService.java
│   ├── UserService.java
│   ├── BlogService.java            # Nghiệp vụ chính blog (13KB)
│   ├── TagService.java
│   ├── FollowService.java
│   ├── ConversationService.java
│   ├── MessageService.java
│   ├── WebSocketService.java
│   ├── AIService.java              # generateTitles, generateSummary
│   ├── AIProviderService.java      # OkHttp → OpenRouter
│   ├── CloudinaryStorageService.java
│   ├── CustomOAuth2UserService.java
│   ├── TwoFactorService.java
│   ├── TotpService.java
│   ├── RecoveryCodeService.java
│   └── AsyncConversationService.java
├── entities/                       # JPA Entities (17 files)
├── dtos/
│   ├── request/                    # 14 request DTOs
│   ├── response/                   # Response DTOs
│   └── ws/                         # WebSocket payloads
├── Repository/                     # Spring Data JPA repositories
├── enums/                          # ErrorCode, AuthProvider, BlogStatus, UserRole, MessageType, UploadType
├── mapper/                         # MapStruct mappers
├── Exception/                      # AppException + GlobalExceptionHandler
├── Validator/                      # Custom validation annotations
├── customAnnotation/
├── Oauth2/
│   ├── OAuth2AuthenticationSuccessHandler.java  # Redirect với JWT sau OAuth2 login
│   ├── OAuth2AuthenticationFailureHandler.java
│   ├── Oauth2UserInfo.java
│   ├── Oauth2UserInfoFactory.java
│   ├── Google/
│   └── Github/
└── Utils/
```

---

## 4. Domain Model (Entities)

### User
- `id` (UUID, generated)
- `email` (unique, indexed)
- `passwordHash` (nullable — OAuth2 users không có)
- `fullName`, `avatarUrl`, `avatarCustomized`
- `provider` (enum: `LOCAL | GOOGLE | GITHUB`)
- `providerId` (nullable, indexed cùng `provider`)
- `role` (enum: `USER | ADMIN`)
- `totpSecret` (nullable), `totpVerified` (boolean)
- Implements `UserDetails` — `getUsername()` trả về `id.toString()`

### Blog
- `id` (UUID), `title`, `content` (TEXT), `summary`, `coverImageUrl`
- `author` (ManyToOne → User, lazy, CASCADE DELETE)
- `status` (enum: `DRAFT | PUBLISHED`)
- `viewCount`
- `blogTags` (OneToMany → BlogTag), `likes` (OneToMany → BlogLike), `views` (OneToMany → BlogView)

### Các entity quan hệ
| Entity | Mô tả |
|---|---|
| `BlogTag` / `BlogTagId` | Blog ↔ Tag (many-to-many qua join table) |
| `BlogLike` / `BlogLikeId` | User like Blog (composite key) |
| `BlogView` / `BlogViewId` | Track lượt xem unique per user |
| `Follow` | Follower → Following (user-to-user) |
| `Conversation` | 1-1 chat room |
| `ConversationParticipant` / `ConversationParticipantId` | User trong conversation |
| `Message` | Tin nhắn trong conversation (type: TEXT/IMAGE/FILE) |
| `Tag` | Tag/category cho blog |
| `RefreshToken` | Lưu refresh token (DB-backed) |
| `InvalidatedToken` | Blacklist access token khi logout |
| `RecoveryCode` | 2FA recovery codes |

---

## 5. Authentication & Security

### Flow đăng nhập Local
1. `POST /auth/login` → validate password → nếu 2FA bật: trả về `tempToken` (30s expiry) → client POST `/auth/login/verify-otp` với OTP → trả về `accessToken` + `refreshToken`
2. Nếu 2FA tắt: trả ngay `accessToken` + `refreshToken`

### Flow OAuth2 (Google/GitHub)
- Spring Security OAuth2 client tự handle redirect
- `CustomOAuth2UserService` — upsert user vào DB
- `OAuth2AuthenticationSuccessHandler` — mint JWT rồi redirect về frontend với token trong query param

### JWT
- Thuật toán: **HS256**
- Secret: `${JWT_SECRET}` (32-char hex)
- Access token expiry: **3600s (1 giờ)**
- Refresh token expiry: **604800s (7 ngày)** — lưu vào DB
- Temp token (2FA): **30000s** (nhưng thực chất là 30 giây trong logic — cần kiểm tra lại)
- `JwtAuthFilter` — chạy trước `UsernamePasswordAuthenticationFilter`, extract user từ token, set vào `SecurityContext`

### Public Endpoints (không cần auth)
```
/auth/**
/users/register
/v3/api-docs/**
/swagger-ui/**
/swagger-ui.html
/blogs/4-viewest
/ws/**
/admin/**
```

### 2FA (TOTP)
- `POST /2fa/enable` → generate TOTP secret + QR code (ZXing)
- `POST /2fa/confirm` → verify OTP → mark `totpVerified = true`
- `POST /2fa/disable` → disable với OTP
- `POST /2fa/recovery-codes/regenerate` → tạo lại recovery codes
- `GET /2fa/recovery-codes/count` → đếm code còn lại
- `POST /2fa/disable-with-recovery` → disable 2FA bằng recovery code

---

## 6. API Endpoints Map

### Auth `/auth`
| Method | Path | Mô tả |
|---|---|---|
| POST | `/auth/register` | Đăng ký mới |
| POST | `/auth/login` | Đăng nhập → có thể trả tempToken nếu 2FA |
| POST | `/auth/login/verify-otp` | Verify OTP sau 2FA login |
| POST | `/auth/introspect` | Kiểm tra token còn hợp lệ không |
| POST | `/auth/logout` | Invalidate access token |
| POST | `/auth/refresh-token` | Lấy access token mới từ refresh token |
| GET | `/auth/me` | Thông tin user hiện tại |
| PUT | `/auth/me` | Update profile (multipart/form-data) |
| PUT | `/auth/me/change-password` | Đổi mật khẩu |

### Blogs `/blogs`
| Method | Path | Mô tả |
|---|---|---|
| POST | `/blogs` | Tạo draft (multipart) |
| POST | `/blogs/publish` | Tạo và publish ngay (multipart) |
| GET | `/blogs` | Tất cả blog published |
| GET | `/blogs/draft` | Draft của user hiện tại |
| GET | `/blogs/publish` | Published blogs của user hiện tại |
| GET | `/blogs/author` | Tất cả blogs của user hiện tại |
| GET | `/blogs/user/{userId}` | Published blogs của user khác |
| GET | `/blogs/related?tags=...&currentBlogId=...` | Blog liên quan theo tag |
| GET | `/blogs/4-viewest` | Top 4 blog nhiều view nhất (PUBLIC) |
| GET | `/blogs/{blogId}` | Chi tiết blog (+ increment view logic) |
| PUT | `/blogs/{blogId}` | Update blog (multipart) |
| PATCH | `/blogs/{blogId}/publish` | Đổi DRAFT → PUBLISHED |
| DELETE | `/blogs/{blogId}` | Xóa blog |
| POST | `/blogs/{blogId}/like` | Toggle like/unlike |
| POST | `/blogs/{blogId}/view` | Increment view count |

### Follow `/follows`
| Method | Path | Mô tả |
|---|---|---|
| POST | `/follows/{targetUserId}` | Follow user |
| DELETE | `/follows/{targetUserId}` | Unfollow user |
| GET | `/follows/followers` | Danh sách followers |
| GET | `/follows/following` | Danh sách following |

### Conversations `/conversations`
| Method | Path | Mô tả |
|---|---|---|
| POST | `/conversations/open?targetUserId=` | Mở hoặc tạo conversation (lazy) |
| GET | `/conversations` | Danh sách conversations |

### Messages `/messages`
| Method | Path | Mô tả |
|---|---|---|
| GET | `/messages/{conversationId}?limit=20&before=` | Lấy tin nhắn (cursor-based pagination) |
| POST | `/messages/{conversationId}` | Gửi tin nhắn |
| PATCH | `/messages/{conversationId}/read` | Mark as read |
| POST | `/messages/upload/chat` | Upload file lên Cloudinary (max 10MB) |
| GET | `/messages/download?url=&fileName=` | Download file từ Cloudinary |

> **Quy tắc chat**: Chỉ được nhắn tin nếu 2 user **mutual follow** nhau (A follow B và B follow A).

### Tags `/tags`
| Method | Path | Mô tả |
|---|---|---|
| GET | `/tags` | Tất cả tags |
| POST | `/tags` | Tạo tag mới |

### AI `/ai`
| Method | Path | Mô tả |
|---|---|---|
| POST | `/ai/generate-titles` | AI tạo 4 tiêu đề từ content |
| POST | `/ai/generate-summary` | AI tạo tóm tắt (max 200 chars) |

### 2FA `/2fa`
(Xem mục 5 ở trên)

### Users `/users`
| Method | Path | Mô tả |
|---|---|---|
| GET | `/users/{userId}` | Thông tin user theo ID |

---

## 7. WebSocket (STOMP/SockJS)

### Endpoint kết nối
```
ws://localhost:8081/ws  (SockJS fallback)
```

### Broker destinations
- `/topic/**` — broadcast
- `/queue/**` — unicast (user-specific)
- `/app/**` — prefix cho @MessageMapping

### Auth WS
- `WebSocketAuthInterceptor` validate JWT trong STOMP `CONNECT` frame header
- Principal = `User` entity → dùng `user.getId().toString()` làm username

### Destinations quan trọng
| Hướng | Destination | Mô tả |
|---|---|---|
| Client → Server | `/app/typing` | Gửi typing indicator |
| Server → Client | `/user/{userId}/queue/messages` | Nhận tin nhắn realtime |
| Server → Client | `/user/{userId}/queue/messages` type=TYPING | Typing indicator |

---

## 8. File Upload (Cloudinary)

- **Avatar**: Upload khi update profile (`PUT /auth/me`)
- **Chat files**: Upload qua `POST /messages/upload/chat` (max 10MB)
- **Blog cover**: Upload khi tạo/update blog
- Config: `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`
- Chỉ cho phép download từ domain: `https://res.cloudinary.com/dr9fmlahy/`

---

## 9. Response Format chuẩn

```java
// ApiResponse<T>
{
  "code": 200,           // HTTP code hoặc custom error code
  "message": "...",      // optional message
  "result": T            // payload, null nếu không có data
}
```

### Error Response
Khi có lỗi, `GlobalExceptionHandler` bắt `AppException` và trả về:
```json
{
  "code": 6001,
  "message": "blog not existed"
}
```
HTTP Status lấy từ `ErrorCode.httpStatus`.

---

## 10. Database Schema (tóm tắt từ Flyway migrations)

### Bảng chính
| Bảng | Mô tả |
|---|---|
| `users` | User accounts |
| `blogs` | Blog posts |
| `tags` | Tag system |
| `blog_tags` | Blog-Tag join table |
| `blog_likes` | Like records (user_id, blog_id) |
| `blog_views` | View records (unique per user) |
| `follows` | Follow relationships |
| `conversations` | Chat rooms |
| `conversation_participants` | User-conversation membership |
| `messages` | Chat messages |
| `refresh_tokens` | DB-backed refresh tokens |
| `invalidated_tokens` | Logout token blacklist |
| `recovery_codes` | 2FA recovery codes |

### Indexes quan trọng
- `idx_users_email` — trên `email`
- `idx_users_provider` — trên `(provider, provider_id)` cho OAuth2 lookup
- `idx_blogs_author` — trên `author_id`
- `idx_blogs_status_created` — trên `(status, created_at)` cho feed query

---

## 11. Enums

```java
enum AuthProvider { LOCAL, GOOGLE, GITHUB }
enum UserRole { USER, ADMIN }
enum BlogStatus { DRAFT, PUBLISHED }
enum MessageType { TEXT, IMAGE, FILE }
enum UploadType { AVATAR, BLOG_COVER, CHAT }

// ErrorCode — code, message, HttpStatus
// Range: 1000-1xxx (system), 2xxx (user/auth), 3xxx (token), 
//        4xxx (post), 5xxx (comment), 6xxx (blog), 7xxx (tag),
//        8xxx (file), 9xxx (follow/chat), 10xxx (conversation)
```

---

## 12. Môi trường & Config

### Profiles
- `dev` (default): port 8081, DB local `localhost:5432/BlogAI`
- `prod`: production settings

### Biến môi trường quan trọng
```bash
# Database
POSTGRES_USER=admin
POSTGRES_PASSWORD=admin
POSTGRES_DB=BlogAI

# OAuth2
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
GITHUB_CLIENT_ID=...
GITHUB_CLIENT_SECRET=...

# JWT
JWT_SECRET=<32-char hex>

# AI
OPENROUTER_API_KEY=sk-or-v1-...

# Cloudinary
CLOUDINARY_CLOUD_NAME=...
CLOUDINARY_API_KEY=...
CLOUDINARY_API_SECRET=...

# Frontend
FRONTEND_URL=http://localhost:5173  # mặc định

# AWS (có trong .env nhưng chưa dùng trong code, có thể legacy)
AWS_ACCESS_KEY=...
AWS_SECRET_KEY=...
AWS_S3_BUCKET=...
AWS_S3_REGION=ap-southeast-1
```

### Docker Compose
```bash
docker-compose up -d  # Chạy PostgreSQL:5432 + pgAdmin:8080
# App chạy local, không dockerize app service
```

---

## 13. Quy ước code

### Naming Conventions
- **Package**: `com.example.blogai` (lowercase, không phải `BlogAI`)
- **Controller**: `@RequestMapping` bỏ `/api/v1` vì đã có ở context-path
- **Service**: constructor injection qua `@RequiredArgsConstructor` + `@FieldDefaults(makeFinal=true)`
- **DTO**: Record hoặc class với Lombok `@Data`

### Pattern phổ biến
```java
// Controller response pattern
return ApiResponse.<T>builder()
        .result(service.method(params))
        .build();

// Lấy user ID
private String getUserId(User user) {
    return user.getId().toString();
}

// Service inject
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class XxxService {
    XxxRepository xxxRepository;
    // ...
}
```

### Exception Handling
```java
throw new AppException(ErrorCode.BLOG_NOT_EXISTED);
// GlobalExceptionHandler bắt và trả ApiResponse với error code
```

---

## 14. Điểm cần lưu ý (Gotchas)

1. **`getPassword()` trả về `""`** (chuỗi rỗng, không phải null) — đây là intentional vì auth bằng JWT, không qua password filter.
2. **`getUsername()` trả về UUID** (không phải email) — dùng UUID làm Spring Security principal username.
3. **Mutual follow để chat**: `FollowService` kiểm tra cả 2 chiều trước khi cho phép tạo conversation.
4. **Blog view dedup**: `BlogView` entity track unique view per user, tránh tính view trùng.
5. **AWS S3 credentials có trong `.env`** nhưng code hiện tại dùng Cloudinary — S3 có thể là legacy hoặc planned.
6. **Spring Boot 4.x** — một số starter artifact đổi tên (e.g., `spring-boot-starter-webmvc-test` thay vì `spring-boot-starter-test`).
7. **Kotlin dependency** — project có Kotlin plugin trong pom.xml, source compile cả Java và Kotlin, nhưng hiện tại code chính là Java.
8. **`@NonFinal`** — dùng để escape `makeFinal = true` khi cần `@Value` injection.

---

## 15. Luồng quan trọng cần hiểu

### Tạo Blog
```
Client POST /blogs (multipart)
  → BlogController.saveDraft()
  → BlogService.saveDraft(request, userId)
    → Upload cover image lên Cloudinary (nếu có)
    → Save Blog entity với status=DRAFT
    → Gán tags
  → Trả BlogResponse
```

### Gửi tin nhắn realtime
```
HTTP POST /messages/{conversationId}
  → MessageService.sendMessage()
    → Kiểm tra user là participant
    → Save Message entity
    → WebSocketService.sendToUser(receiverId, "/queue/messages", payload)
  → Trả MessageResponse (qua HTTP)
Client WS nhận thông báo qua /user/{id}/queue/messages
```

### AI Feature
```
POST /ai/generate-titles { content: "..." }
  → AIController → AIService.generateTitles(content)
    → Truncate content tới 3000 chars
    → AIProviderService.chat(prompt)
      → OkHttp POST https://openrouter.ai/api/v1/chat/completions
      → Model: deepseek/deepseek-v4-flash
    → Parse JSON array → List<String>
  → Trả 4 tiêu đề
```

---

*File này được tạo tự động ngày 2026-08-05 bởi AI agent để tăng tốc onboarding.*
*Cập nhật file này khi có thay đổi kiến trúc lớn.*
