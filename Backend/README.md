# BlogAI - Nền Tảng Blog Tích Hợp AI

BlogAI là một hệ thống cung cấp nền tảng viết blog hiện đại được tích hợp trí tuệ nhân tạo (AI), hỗ trợ người dùng tạo ra các bài viết chất lượng một cách nhanh chóng. 

## 🎯 Mục Đích và Công Dụng
Mục đích của BlogAI là mang lại một không gian để mọi người có thể chia sẻ kiến thức, viết blog, và kết nối với nhau. Nhờ vào sức mạnh của AI, nền tảng giúp tác giả vượt qua rào cản bí ý tưởng bằng cách tự động sinh ra tiêu đề và tóm tắt hấp dẫn cho nội dung bài viết. Bên cạnh đó, tính năng nhắn tin theo thời gian thực (real-time chat) cho phép những người dùng có tương tác theo dõi nhau dễ dàng giao tiếp, trao đổi trực tiếp trên nền tảng.

## 🏗️ Kiến Trúc Hệ Thống
Hệ thống được xây dựng theo mô hình **RESTful API Backend**, kết hợp với **WebSocket** để xử lý các tính năng realtime.

- **Backend Framework**: Phát triển dựa trên nền tảng **Java 21** và **Spring Boot 4.0.x**.
- **Database**: Sử dụng **PostgreSQL 16** cho việc lưu trữ dữ liệu với kiến trúc quan hệ chặt chẽ. Cơ sở dữ liệu được quản lý version và tự động migrate thông qua **Flyway**.
- **Security**: Đảm bảo bảo mật đa lớp thông qua Spring Security kết hợp với JWT (JSON Web Token), hỗ trợ nhiều hình thức đăng nhập, từ hệ thống nội bộ (Local - có tích hợp xác thực 2 lớp 2FA) đến **OAuth2** (đăng nhập bằng Google, GitHub).
- **Storage**: Mọi dữ liệu media (ảnh đại diện, ảnh bìa blog, tệp đính kèm trong chat) được lưu trữ và phân phối trên nền tảng đám mây qua **Cloudinary**.
- **AI Integration**: Giao tiếp trực tiếp với các mô hình ngôn ngữ lớn (LLMs, cụ thể là `deepseek-v4-flash`) thông qua API của **OpenRouter** để xử lý các tác vụ về phân tích và tạo nội dung tự động.
- **Realtime**: Sử dụng giao thức STOMP over SockJS trên nền tảng **Spring WebSocket** để thực hiện các luồng giao tiếp thời gian thực như nhắn tin và nhận trạng thái.

## 🛠️ Thư Viện và Công Nghệ Sử Dụng

- **Ngôn ngữ**: Java 21
- **Framework Chính**: Spring Boot 4.0.3 (`spring-boot-starter-webmvc`, `spring-boot-starter-webflux`, `spring-boot-starter-data-jpa`, `spring-boot-starter-websocket`)
- **Bảo mật & Phân quyền**: 
  - Spring Security, Spring Boot OAuth2 Client
  - **JJWT (0.12.6)** & **Nimbus JOSE JWT**: Xử lý, mã hóa và giải mã JWT token.
- **Cơ sở dữ liệu**: PostgreSQL JDBC driver, **Flyway** để quản lý cấu trúc dữ liệu.
- **Xử lý Dữ liệu & Mapping**:
  - **MapStruct (1.6.2)**: Tự động ánh xạ dữ liệu nhanh chóng giữa Entities và DTOs.
  - **Lombok**: Giảm thiểu mã nguồn lặp lại (boilerplate code).
- **Tích hợp bên thứ 3**:
  - **Cloudinary (1.36.0)**: Quản lý file upload an toàn.
  - **OkHttp (4.12.0)**: HTTP Client để kết nối mạnh mẽ tới OpenRouter AI.
  - **ZXing (3.5.3)** & **commons-codec**: Tạo mã QR và Base32 Encode cho tính năng bảo mật 2 lớp (TOTP/2FA).
  - **Jsoup (1.17.2)**: Xử lý và phân tích cú pháp HTML an toàn.
- **Tài liệu API**: **SpringDoc OpenAPI (3.0.1)** cung cấp giao diện Swagger UI tự động chuẩn hóa.

## 🚀 Các Chức Năng Chính

1. **Quản lý Tài Khoản và Xác Thực**:
   - Đăng ký và Đăng nhập thông thường.
   - Đăng nhập nhanh qua Mạng Xã Hội (Google, GitHub).
   - Quản lý profile người dùng, cập nhật ảnh đại diện.
   - Quản lý vòng đời Token linh hoạt (Access Token, Refresh Token), cơ chế thu hồi Token.

2. **Quản lý Blog**:
   - Trình soạn thảo bài viết: Lưu nháp (Draft) và Xuất bản (Publish).
   - Gắn ảnh bìa, phân loại bài viết bằng hệ thống Thẻ (Tags).
   - Khám phá: Xem các bài viết liên quan, top các bài viết nhiều view nhất, danh sách bài viết theo tác giả.
   - Tương tác: Tính năng Like và hệ thống đếm lượt xem (View) thông minh, tự động lọc trùng lặp cho mỗi người dùng.

3. **Mạng Xã Hội Thu Nhỏ**:
   - Theo dõi (Follow) và Hủy theo dõi (Unfollow) các tác giả mà bạn yêu thích.
   - Xem thống kê danh sách người theo dõi và những người đang theo dõi.

4. **Bảo Mật Tăng Cường (2FA - Two-Factor Authentication)**:
   - Kích hoạt xác thực bảo mật 2 bước thông qua ứng dụng authenticator (Google Authenticator, Authy...) với mã QR.
   - Cung cấp mã khôi phục dự phòng (Recovery codes) để truy cập tài khoản khi mất thiết bị.

## 🌟 Chức Năng Nổi Bật

1. **Trợ Lý Trí Tuệ Nhân Tạo (AI Assistant)**
   - **AI toolbar**: bôi đen text để hiển thị AItoolbar, hỗ trợ các chức năng như shorten, expand, tone(formal, ...), ... 
   - **Tự động tóm tắt**: AI sẽ trích xuất những ý chính và viết một đoạn tóm tắt ngắn (dưới 200 ký tự) cuốn hút người đọc ngay từ cái nhìn đầu tiên.

2. **Nhắn Tin Thời Gian Thực (Realtime Chat)**
   - Không chỉ là một nền tảng đọc viết, BlogAI cho phép những người dùng **theo dõi chéo nhau (mutual follow)** được mở phòng chat và nhắn tin trực tiếp 1-1.
   - **Trải nghiệm mượt mà**: Hiển thị trạng thái "đang soạn tin nhắn..." (Typing indicator) trực tiếp ngay lập tức nhờ sức mạnh của WebSocket.
   - **Chia sẻ đa phương tiện**: Hỗ trợ gửi tin nhắn văn bản, hình ảnh, và các tệp đính kèm với dung lượng lớn.
   - **Lưu trữ hiệu quả**: Cơ chế cuộn để tải thêm tin nhắn cũ (cursor-based pagination) giúp hiệu suất chat room luôn mượt mà.
