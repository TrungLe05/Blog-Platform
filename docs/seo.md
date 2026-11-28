# Codequill: SEO và Google Search Console

Mục tiêu: Google đọc được các bài viết đã publish và đưa chúng vào kết quả tìm kiếm.

## 1. Những gì code đã làm (nhánh `feature/seo`)

| Phần | Cách làm |
|---|---|
| Khách đọc được bài | `GET /blogs`, `/blogs/{id}`, `/blogs/related`, `/tags`, `/tags/top-views`, `/tags/top-likes`, `/tags/trending-groups` công khai (chỉ GET; `SecurityConfig.PUBLIC_READ_ENDPOINTS`). Bản nháp và bài bị ẩn vẫn trả 404 (`BlogService.findVisibleBlog`). Trước đây mọi API này trả 401, nên Google chỉ thấy trang đăng nhập. |
| Không đẩy khách sang `/login` | Khách chưa đăng nhập gặp 401 thì trang tự xử lý, không bị đăng xuất và chuyển hướng (`axiosClient`). Trang bài viết không gọi API cần đăng nhập (đếm lượt xem) cho khách; bấm Like/Follow thì mới đưa sang trang đăng nhập. |
| Trang chủ cho khách | Khách thấy cả feed bài mới và thanh bên (bài đọc nhiều, chủ đề), nên Google đi theo được link tới từng bài. |
| `sitemap.xml` | `GET /api/v1/seo/sitemap.xml`, Caddy phục vụ ở `https://codequill.tech/sitemap.xml`. Gồm trang chủ, Explore và mọi bài đã publish không bị ẩn, có `lastmod`. Cache 10 phút. |
| `robots.txt` | `https://codequill.tech/robots.txt`: cho phép tất cả, chặn các trang riêng tư (`/dashboard`, `/messages`, `/admin`, `/user/`, `/login`, `/register`, `/verify-email`, `/oauth2/`, `/auth/`, `/api/`), trỏ tới sitemap. |
| Thẻ meta mỗi trang | `shared/lib/seo.ts` (`useSeo`): `<title>`, `description`, `canonical`, `robots`, Open Graph, Twitter card. Trang riêng tư có `noindex`. |
| Dữ liệu có cấu trúc | Trang bài viết có JSON-LD `BlogPosting` (tiêu đề, mô tả, ảnh cover, ngày đăng/sửa, tác giả, tag), để Google hiểu đây là bài viết. API trả thêm `publishedAt`, `updatedAt` dạng ISO-8601. |
| Tốc độ tải | Tách code theo trang: trang đọc bài tải ~474 KB JS thay vì ~1,5 MB; editor, chat, admin chỉ tải khi mở. |

URL của sitemap, robots và canonical lấy từ `FRONTEND_URL` (backend) và domain đang mở (frontend), nên trên production phải là `https://codequill.tech`.

## 2. Google Search Console

### 2.1 Thêm và xác minh website

1. Vào **search.google.com/search-console**, đăng nhập Google.
2. **Add property** → chọn **Domain** (bao trùm cả `www` và `https`), nhập `codequill.tech`.
3. Google đưa một bản ghi **TXT** dạng `google-site-verification=…`. Thêm vào Namecheap → Advanced DNS:
   - Type: `TXT Record`, Host: `@`, Value: chuỗi Google đưa.
   - Host là `@`, **không** ghi `codequill.tech` (Namecheap tự thêm domain, giống lỗi lặp domain với DKIM trước đây).
4. Quay lại Search Console bấm **Verify**. DNS có thể cần vài phút đến vài giờ; nếu chưa được thì thử lại sau.

### 2.2 Gửi sitemap

1. Mở `https://codequill.tech/sitemap.xml` trong trình duyệt để chắc nó trả XML có danh sách bài.
2. Search Console → **Sitemaps** → ô *Add a new sitemap* nhập `sitemap.xml` → **Submit**.
3. Trạng thái phải là **Success** và có số URL tìm thấy. Google đọc lại sitemap định kỳ; bài mới tự xuất hiện trong đó, không cần gửi lại.

### 2.3 Yêu cầu Google đọc ngay vài trang

1. **URL inspection** (ô tìm kiếm trên cùng) → dán `https://codequill.tech/`.
2. Bấm **Test live URL** → **View tested page** → **Screenshot**: phải thấy feed bài viết, không phải trang đăng nhập hay trang trắng.
3. Bấm **Request indexing**. Làm tương tự với `/explore` và vài bài quan trọng (giới hạn khoảng 10 lần/ngày).

### 2.4 Theo dõi

- **Pages** (Indexing): số trang đã vào chỉ mục và lý do trang nào bị loại. Các trang `noindex` (đăng nhập, dashboard) bị loại là đúng.
- **Performance**: số lần hiển thị, lượt bấm, từ khoá người dùng tìm.
- **Core Web Vitals** và **Enhancements**: tốc độ trang và dữ liệu có cấu trúc (BlogPosting).

Lần đầu thường mất từ vài ngày đến vài tuần để bài xuất hiện trên Google. Có thể thêm Bing: **Bing Webmaster Tools** → *Import from Google Search Console*.

## 3. Viết bài để dễ được tìm thấy

Code chỉ giúp Google đọc được trang; thứ hạng phụ thuộc phần lớn vào nội dung:

- **Tiêu đề** cụ thể, có từ khoá người ta thật sự gõ: "Phân trang bằng cursor trong Spring Boot" tốt hơn "Một vài ghi chú". Nên dưới khoảng 60 ký tự để không bị cắt trên Google.
- **Tóm tắt (summary)** là đoạn mô tả hiện dưới tiêu đề trên Google: 1–2 câu, khoảng 120–155 ký tự, nói người đọc sẽ học được gì.
- **Ảnh cover** rõ ràng; ảnh này cũng là ảnh xem trước khi chia sẻ link.
- **Tag** đúng chủ đề: trang Explore và bài liên quan dùng tag để nối các bài với nhau.
- Nội dung có tiêu đề phụ, đoạn code, ví dụ cụ thể. Không chép nội dung từ nơi khác (Google xếp hạng bản gốc).
- Chia sẻ link bài lên mạng xã hội, diễn đàn, GitHub README: link từ bên ngoài giúp Google tìm và tin tưởng trang hơn.

## 4. Giới hạn còn lại

- Codequill là SPA: Google chạy JavaScript nên đọc được nội dung và thẻ meta, nhưng **Facebook, Zalo, Slack… không chạy JavaScript**. Khi chia sẻ link một bài lên đó, ảnh và tiêu đề xem trước là mặc định của site, chưa phải của bài. Muốn có preview đúng từng bài cần render phía server (hoặc pre-render) cho `/blog/{id}`: đây là việc tiếp theo nếu cần.
- URL bài viết dùng id (`/blog/7523f735-…`), chưa có slug chứa từ khoá. Ảnh hưởng tới thứ hạng nhỏ; có thể thêm sau.
- Trang hồ sơ người viết (`/user/{id}`) vẫn cần đăng nhập nên không được đưa vào sitemap.
