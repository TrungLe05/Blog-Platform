# Codequill

Nền tảng blog cho người viết về IT: soạn bài cùng trợ lý AI, xuất bản, theo dõi nhau và trò chuyện theo thời gian thực.

[![CI](https://github.com/TrungLe05/Blog-Platform/actions/workflows/ci.yml/badge.svg)](https://github.com/TrungLe05/Blog-Platform/actions/workflows/ci.yml)

Website: <https://codequill.tech>

> Dự án trước đây tên là **BlogAI**. Package Java `com.example.blogai`, tên database và một số key trong trình duyệt vẫn giữ tên cũ.

## Tính năng

- **Viết bài:** editor TipTap (code block có highlight, ảnh, video YouTube), tự lưu nháp, gắn tag có gợi ý.
- **Trợ lý AI:** gợi ý tiêu đề, tóm tắt, viết lại đoạn được chọn (cải thiện, rút gọn, mở rộng, sửa ngữ pháp, đổi giọng văn) và chấm điểm bài trước khi đăng.
- **Đọc và khám phá:** khách đọc không cần đăng nhập; có like, đếm lượt xem, bài liên quan, chủ đề nổi bật, sitemap và meta cho SEO.
- **Kết nối:** follow tác giả; hai người follow nhau thì mở được chat realtime (đang gõ, đã đọc, gửi file) và nhận thông báo.
- **Tài khoản:** đăng ký có xác minh email, đăng nhập Google/GitHub, 2FA (TOTP) kèm mã khôi phục.
- **Quản trị:** quản lý người dùng, kiểm duyệt bài bằng AI và báo cáo của người đọc, chỉnh prompt AI, nhật ký hành động, biểu đồ metrics.

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (JWT, OAuth2), Spring Data JPA, Flyway, MapStruct |
| Frontend | React 19, TypeScript, Vite 8, Tailwind CSS 4, shadcn / Base UI, Zustand, TipTap |
| Dữ liệu | PostgreSQL 16, Amazon S3 (ảnh, file chat) |
| Realtime | STOMP qua SockJS |
| AI | OpenRouter (mặc định `deepseek/deepseek-v4-flash`) |
| Vận hành | Docker, Caddy, GitHub Actions, AWS (EC2, RDS, SES), Prometheus / Grafana Cloud |

## Kiến trúc

```mermaid
flowchart LR
    B[Trình duyệt] -->|HTTPS| C[Caddy<br/>React SPA]
    C -->|"/api/* (REST, WebSocket)"| S[Spring Boot]
    S --> P[(PostgreSQL)]
    S --> S3[(Amazon S3)]
    S --> O[OpenRouter]
    S --> M[Amazon SES]
    B -->|"ảnh, file"| S3
```

Trên production, website và API dùng chung một domain. Khi chạy local, Vite (`:5173`) gọi thẳng backend (`:8082`).

## Chạy trên máy local

**Cần có:** JDK 21, Node.js 24, Docker.

### 1. Cấu hình

```bash
cp .env.example .env
cp Frontend/.env.example Frontend/.env
```

Điền `.env` ở root:

| Biến | Ghi chú |
|---|---|
| `JWT_SECRET` | Bắt buộc, ít nhất 32 ký tự |
| `OPENROUTER_API_KEY` | Cần key thật để dùng AI |
| `AWS_S3_BUCKET`, `AWS_REGION`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | Cần giá trị thật để upload ảnh, file |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GITHUB_CLIENT_ID_DEV`, `GITHUB_CLIENT_SECRET_DEV` | Cần giá trị thật để đăng nhập Google/GitHub |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Tùy chọn: tạo tài khoản ADMIN đầu tiên khi khởi động (mật khẩu từ 12 ký tự) |

Chưa có key của dịch vụ nào thì điền tạm một chuỗi bất kỳ, ví dụ `placeholder`. **Đừng để trống client ID của Google/GitHub**, vì backend sẽ không khởi động được.

Redirect URI khi tạo OAuth app cho local: `http://localhost:8082/api/v1/login/oauth2/code/google` và `.../code/github`.

### 2. Database

```bash
docker compose up -d db
```

Flyway tự tạo bảng khi backend khởi động. Muốn dùng pgAdmin (`http://localhost:8081`) thì chạy thêm `docker compose up -d pgadmin`.

### 3. Backend

Spring Boot không tự đọc `.env`. Với IntelliJ, cài plugin EnvFile rồi chạy cấu hình `BlogAIApplication` có sẵn. Với terminal, nạp biến trước khi chạy:

```bash
# macOS / Linux / Git Bash
cd Backend
set -a; source ../.env; set +a
./mvnw spring-boot:run
```

```powershell
# Windows PowerShell
cd Backend
Get-Content ..\.env | Where-Object { $_ -match '^[^#=]+=' } | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "env:$k" $v }
.\mvnw.cmd spring-boot:run
```

- API: `http://localhost:8082/api/v1`
- Swagger UI: `http://localhost:8082/api/v1/swagger-ui` (tắt trên production)

### 4. Frontend

```bash
cd Frontend
npm install
npm run dev
```

Mở `http://localhost:5173`. Ở local, email xác minh không được gửi đi mà in ra log của backend; mở link trong log để kích hoạt tài khoản. Tài khoản ADMIN phải bật 2FA trong Settings thì mới vào được `/admin`.

## Kiểm tra

```bash
# Backend: cần database đang chạy và các biến môi trường ở trên
cd Backend && ./mvnw test

# Frontend
cd Frontend && npm run lint && npm run build
```

## Cấu trúc thư mục

```
Backend/             API Spring Boot, chia package theo tính năng (auth, blog, chat, ai, ...)
Frontend/            SPA React: src/app → src/pages → src/features → src/shared
deploy/              Docker Compose production, script deploy, dashboard Grafana
docs/                Tài liệu thiết kế, triển khai, audit
.github/workflows/   CI và CD
docker-compose.yml   PostgreSQL + pgAdmin cho local
```

## Quy trình phát triển

1. Tạo nhánh `feature/<tên-ngắn>` từ `develop`.
2. Commit theo [Conventional Commits](https://www.conventionalcommits.org/), ví dụ `fix(blog): ...`.
3. Mở PR vào `develop`; check `CI passed` phải xanh.
4. Phát hành bằng PR từ `develop` vào `main`. Push lên `main` sẽ chạy CD: test, build image, chờ duyệt, rồi deploy lên EC2 (tự rollback nếu bản mới không healthy).

## Tài liệu

- [Triển khai lên AWS](docs/deploy-aws.md)
- [SEO và Google Search Console](docs/seo.md)
- [Thiết kế chức năng ADMIN](docs/admin-roadmap.md)
- Audit: [25/11/2026](docs/audit-2026-11-25.md), [28/11/2026](docs/audit-2026-11-28.md)
- [CLAUDE.md](CLAUDE.md): ghi chú kiến trúc và convention chi tiết (tiếng Anh)
