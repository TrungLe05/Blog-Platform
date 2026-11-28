# Deploy Codequill lên AWS (EC2 + RDS + S3) với GitHub Actions CD

## Kiến trúc

```
                Internet
                   │  80/443
        ┌──────────▼───────────────────────────── VPC codequill (10.0.0.0/16) ─┐
        │  Public subnet (2 AZ)                                                 │
        │   EC2 (Ubuntu 24.04, Elastic IP, SG codequill-web)                    │
        │    └─ docker compose: web (Caddy: HTTPS + React build + /api proxy)  │
        │                       backend (Spring Boot, chỉ nhận từ Caddy)        │
        │                │ 5432                                                 │
        │  Private subnet (2 AZ)                                                │
        │   RDS PostgreSQL 16 (không public, SG codequill-db: chỉ từ codequill-web) │
        └───────────────────────────────────────────────────────────────────────┘
  S3 bucket (media)  ← EC2 ghi qua IAM role, trình duyệt đọc qua URL public
  GHCR (ghcr.io)     ← GitHub Actions đẩy image, EC2 kéo image khi deploy
```

Luồng CD (`.github/workflows/cd.yml`), chạy khi push lên `main` hoặc bấm tay ở tab Actions:

1. **prepare**: checkout commit, tính tag image (12 ký tự đầu của SHA).
2. **checks**: chạy lại CI (`checks.yml`: test backend + lint/build frontend). Bỏ qua được bằng `skip_checks` khi chạy tay.
3. **build**: build 2 image và đẩy lên GHCR: `codequill-backend` và `codequill-frontend` (Caddy chứa sẵn bản build React).
4. **deploy**: chờ duyệt ở environment `production`, rồi `deploy/deploy.sh` SSH vào EC2 và chạy `deploy/remote-deploy.sh`.
   - Script này chạy `docker compose pull` rồi `up --wait`.
   - Nếu release mới không healthy, script tự quay về release trước.
5. **smoke test**: gọi `https://<domain>/` và `/api/v1/actuator/health`.

Frontend và API dùng chung một domain (Caddy chuyển `/api/*` sang backend), nên không gặp vấn đề CORS hay cookie cross-site. Vercel không còn cần thiết.

Region khuyên dùng: **ap-southeast-1 (Singapore)**, gần Việt Nam nhất. Mọi tài nguyên bên dưới đều tạo trong cùng region này, kể cả S3 bucket.

---

## 1. VPC riêng cho project

**VPC** → **Create VPC** → chọn **VPC and more**:

| Mục | Giá trị |
|---|---|
| Name tag auto-generation | `codequill` |
| IPv4 CIDR | `10.0.0.0/16` |
| Number of AZs | `2` (RDS bắt buộc subnet group trải trên 2 AZ) |
| Public subnets | `2` |
| Private subnets | `2` |
| NAT gateways | **None** (RDS không cần ra Internet; NAT tốn khoảng 30+ USD/tháng) |
| VPC endpoints | **S3 Gateway** (miễn phí) |
| DNS hostnames / DNS resolution | bật cả hai |

Kết quả: VPC `codequill-vpc`, 2 subnet public (có route ra Internet Gateway), 2 subnet private.

## 2. Security groups

**EC2** → **Security Groups** → **Create**, chọn VPC `codequill-vpc`:

**`codequill-web`** (gắn vào EC2)

| Type | Port | Source | Ghi chú |
|---|---|---|---|
| HTTP | 80 | `0.0.0.0/0` | Caddy chuyển sang HTTPS, Let's Encrypt cần cổng này |
| HTTPS | 443 | `0.0.0.0/0` | |
| Custom UDP | 443 | `0.0.0.0/0` | HTTP/3 (không bắt buộc) |
| SSH | 22 | `0.0.0.0/0` | xem lưu ý bên dưới |

> **Về SSH:** runner của GitHub Actions không có IP cố định, nên cổng 22 phải mở rộng thì CD mới SSH vào được.
>
> Bù lại, Ubuntu trên EC2 chỉ cho đăng nhập bằng key (đã tắt đăng nhập bằng mật khẩu). Giữ private key thật kỹ. Nếu sau này muốn đóng cổng 22, có thể chuyển sang AWS SSM Session Manager.

**`codequill-db`** (gắn vào RDS)

| Type | Port | Source |
|---|---|---|
| PostgreSQL | 5432 | security group `codequill-web` (chọn theo SG, không theo IP) |

## 3. RDS PostgreSQL

1. **RDS** → **Subnet groups** → **Create**: tên `codequill-db-subnets`, VPC `codequill-vpc`, chọn 2 AZ và **2 subnet private**.
2. **RDS** → **Create database** → **Standard create**:

| Mục | Giá trị |
|---|---|
| Engine | PostgreSQL **16.x** |
| Template | Free tier (nếu tài khoản còn) hoặc Dev/Test |
| DB instance identifier | `codequill-db` |
| Master username | `codequill` |
| Credentials management | **Self managed**: đặt mật khẩu mạnh và lưu lại |
| Instance class | `db.t4g.micro` (đủ cho giai đoạn đầu) |
| Storage | gp3, 20 GiB, bật autoscaling (giới hạn tối đa 50 GiB) |
| Availability | Single-AZ (Multi-AZ khi cần HA, giá gấp đôi) |
| VPC / Subnet group | `codequill-vpc` / `codequill-db-subnets` |
| Public access | **No** |
| Security group | `codequill-db` (bỏ `default`) |
| Additional configuration → Initial database name | `BlogAI` |
| Backup retention | 7 ngày |
| Deletion protection | bật |

Tạo xong, chép **Endpoint** (dạng `codequill-db.xxxx.ap-southeast-1.rds.amazonaws.com`). Flyway sẽ tự tạo bảng ở lần backend khởi động đầu tiên.

## 4. IAM role cho EC2 (để ghi S3, không cần access key)

1. **IAM** → **Policies** → **Create policy** → JSON (thay `TEN-BUCKET`), đặt tên `CodequillS3Media`:
   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       { "Effect": "Allow", "Action": ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"],
         "Resource": "arn:aws:s3:::TEN-BUCKET/*" },
       { "Effect": "Allow", "Action": "s3:ListBucket", "Resource": "arn:aws:s3:::TEN-BUCKET" }
     ]
   }
   ```
2. **IAM** → **Roles** → **Create role** → Trusted entity **AWS service / EC2** → gắn `CodequillS3Media` → tên `codequill-ec2`.

AWS SDK trong backend tự lấy credential tạm thời từ role này. Vì vậy `.env` trên server **không cần** `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`. Có thể xoá access key của IAM user đã tạo cho môi trường dev nếu không dùng nữa.

### Gửi email xác minh qua Amazon SES (audit 28/11 S-3)

Đăng ký bằng email gửi link `https://<domain>/verify-email?token=…`; chưa xác minh thì không đăng nhập được.

1. **SES** (cùng region, ví dụ `ap-southeast-1`) → **Identities** → **Create identity** → **Domain** → thêm các bản ghi DKIM vào DNS của domain.
2. Tài khoản SES mới nằm trong *sandbox* (chỉ gửi được tới địa chỉ đã xác minh): **Account dashboard** → **Request production access**.
3. Gắn thêm vào role `codequill-ec2` một policy (thay `DOMAIN`, `ACCOUNT_ID`):
   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       { "Effect": "Allow", "Action": "ses:SendEmail",
         "Resource": "arn:aws:ses:ap-southeast-1:ACCOUNT_ID:identity/DOMAIN" }
     ]
   }
   ```
4. Trong `/opt/codequill/.env`: `MAIL_PROVIDER=ses`, `MAIL_FROM=no-reply@DOMAIN`. Với `MAIL_PROVIDER=log` (mặc định), link chỉ được ghi vào log của backend.

## 5. SSH key

Tạo một cặp key trên máy bạn. Cùng một key này dùng cho cả bạn lẫn GitHub Actions; nếu muốn tách riêng thì tạo thêm một key thứ hai.

```powershell
ssh-keygen -t ed25519 -C "codequill-deploy" -f "$HOME\.ssh\codequill-deploy"
```

**EC2** → **Key pairs** → **Actions** → **Import key pair**: tên `codequill-deploy`, dán nội dung file `codequill-deploy.pub`.

> Private key (`codequill-deploy`, không có `.pub`) **không bao giờ** commit vào repo. Nó chỉ nằm trên máy bạn và trong GitHub secret `EC2_SSH_KEY`.

## 6. EC2 instance

**EC2** → **Launch instance**:

| Mục | Giá trị |
|---|---|
| Name | `codequill-app` |
| AMI | **Ubuntu Server 24.04 LTS**, 64-bit **(x86)**; image build trên runner là amd64 |
| Instance type | **t3.small** (2 vCPU, 2 GiB) + 2 GiB swap từ user data; lên **t3.medium** nếu RAM căng |
| Key pair | `codequill-deploy` |
| Network | VPC `codequill-vpc`, **subnet public**, Auto-assign public IP: Enable |
| Security group | `codequill-web` |
| Storage | 30 GiB gp3 |
| Advanced → IAM instance profile | `codequill-ec2` |
| Advanced → Metadata version | **V2 only** |
| Advanced → Metadata response hop limit | **2** (để container Docker lấy được credential của IAM role) |
| Advanced → User data | dán toàn bộ nội dung `deploy/ec2-user-data.sh` |

User data sẽ cài Docker Engine và compose plugin, tạo 2 GiB swap, và tạo thư mục `/opt/codequill` thuộc user `ubuntu`.

Sau đó: **Elastic IPs** → **Allocate** → **Associate** với `codequill-app`. Nhờ vậy IP không đổi khi stop/start instance. AWS tính phí IPv4 public khoảng 3.6 USD/tháng.

## 7. Domain

- **Có domain:** tạo record `A` (ví dụ `codequill.example.com`) trỏ tới Elastic IP.
- **Chưa có domain:** dùng `<ip-với-dấu-gạch>.sslip.io`. Ví dụ IP `13.250.10.20` thì domain là `13-250-10-20.sslip.io`, tự trỏ về IP đó, và Let's Encrypt vẫn cấp chứng chỉ được.

Từ đây về sau, `DOMAIN` là tên miền bạn đã chọn ở bước này.

## 8. Chuẩn bị server lần đầu

```powershell
ssh -i "$HOME\.ssh\codequill-deploy" ubuntu@<ELASTIC_IP>
```

Trên server:

```bash
docker version && docker compose version     # user data đã chạy xong (nếu chưa, chờ 1–2 phút)

# Kiểm tra EC2 kết nối được RDS
docker run --rm -it postgres:16 psql "host=<RDS_ENDPOINT> user=codequill dbname=BlogAI sslmode=require" -c "select 1"

# Tạo file cấu hình của app
cd /opt/codequill
nano .env        # dán nội dung deploy/production.env.example rồi điền giá trị thật
chmod 600 .env
```

Các giá trị chính trong `.env`:
- `SITE_ADDRESS=DOMAIN` (không có `https://`).
- `FRONTEND_URL` và `ALLOWED_ORIGINS`: `https://DOMAIN`.
- `JDBC_DATABASE_URL=jdbc:postgresql://<RDS_ENDPOINT>:5432/BlogAI`, cùng username và password của RDS.
- `JWT_SECRET`: tạo bằng `openssl rand -base64 48`.
- `AWS_S3_BUCKET`, `AWS_REGION`: không cần access key vì đã có IAM role.

**Cập nhật redirect URI của OAuth:**
- Google Cloud Console → Credentials: `https://DOMAIN/api/v1/login/oauth2/code/google`
- GitHub → Settings → Developer settings → OAuth Apps (app dành cho prod): `https://DOMAIN/api/v1/login/oauth2/code/github`

Lấy host key của server để GitHub kiểm tra đúng máy. Chạy lệnh này trên máy bạn, kết quả dùng làm secret `EC2_KNOWN_HOSTS` ở bước 9:

```powershell
ssh-keyscan -t ed25519 <ELASTIC_IP>
```

## 9. GitHub: secrets, variable, environment

Vào repo → **Settings**:

1. **Environments** → **New environment** `production`:
   - **Required reviewers**: thêm chính bạn. Mỗi lần deploy phải bấm Approve, đây là bước "delivery" thủ công.
   - **Deployment branches and tags**: Selected → `main` (thêm pattern tag nếu muốn deploy bằng tag).
   - **Environment secrets**:

     | Secret | Giá trị |
     |---|---|
     | `EC2_HOST` | Elastic IP (hoặc DOMAIN) |
     | `EC2_USER` | `ubuntu` |
     | `EC2_SSH_KEY` | toàn bộ nội dung file private key `codequill-deploy`, kể cả dòng BEGIN/END |
     | `EC2_KNOWN_HOSTS` | output của `ssh-keyscan` ở bước 8 |

2. **Secrets and variables** → **Actions** → tab **Variables** → **New repository variable**: `PUBLIC_URL` = `https://DOMAIN`, không có `/` ở cuối.

3. **Actions** → **General** → Workflow permissions: để mặc định (read). Workflow tự xin quyền `packages: write` khi cần.

Image trên GHCR mặc định là private. Job deploy chuyển token tạm thời của workflow sang server để `docker login` và pull, rồi logout ngay, nên không cần tạo PAT.

## 10. Deploy

- **Tự động:** merge PR `develop` → `main`. Workflow CD chạy, rồi dừng chờ bạn Approve ở environment `production`.
- **Bằng tay:** **Actions** → **CD** → **Run workflow**, chọn `ref` (branch, tag hoặc SHA). Chỉ tick `skip_checks` khi commit đó đã pass CI.

Lần đầu, Caddy cần khoảng 30 giây để lấy chứng chỉ HTTPS. Sau đó mở `https://DOMAIN`.

Xem log và trạng thái trên server:

```bash
cd /opt/codequill
docker compose -p codequill -f docker-compose.prod.yml --env-file .env --env-file release.env ps
docker compose -p codequill -f docker-compose.prod.yml --env-file .env --env-file release.env logs -f backend
```

**Rollback:**
- **Cách 1:** chạy CD bằng tay với `ref` là commit cũ và tick `skip_checks`.
- **Cách 2:** trên server, quay về release ngay trước đó:
  ```bash
  cd /opt/codequill && cp release.env.previous release.env && bash remote-deploy.sh --restart
  ```

### Tạo tài khoản ADMIN (docs/admin-roadmap.md §1.2)

Không có giao diện nâng quyền. Tài khoản ADMIN đầu tiên do backend tạo khi khởi động (`ApplicationInitConfig`), từ `/opt/codequill/.env`:

```
ADMIN_EMAIL=admin@DOMAIN
ADMIN_PASSWORD=<ít nhất 12 ký tự>
ADMIN_FULL_NAME=Administrator
```

1. Deploy (hoặc `bash remote-deploy.sh --restart`). Log backend ghi `Created the initial ADMIN account …`. Tài khoản không cần xác minh email.
2. Đăng nhập, **bật 2FA** (Settings → Security). Trang `/admin` chỉ mở khi đã bật 2FA.
3. **Xoá `ADMIN_PASSWORD` khỏi `.env`.** Các lần khởi động sau không đổi mật khẩu của tài khoản đã có.

Nếu email đó đã có tài khoản: tài khoản được nâng lên ADMIN chỉ khi email đã được xác minh; mật khẩu giữ nguyên. ADMIN khác thêm bằng SQL trên RDS: `UPDATE users SET role = 'ADMIN' WHERE email = '…';` (hạ quyền: `role = 'USER'`).

### Metrics với Grafana Cloud (docs/admin-roadmap.md §4.2)

1. Tạo tài khoản Grafana Cloud (gói miễn phí), chọn region gần nhất.
2. **My Account** → stack → **Prometheus** → **Details**: lấy *Remote Write Endpoint* và *Username*; tạo một access policy token có quyền `metrics:write`.
3. Thêm vào `/opt/codequill/.env`:
   ```
   COMPOSE_PROFILES=metrics
   GRAFANA_CLOUD_PROMETHEUS_URL=https://prometheus-prod-XX-....grafana.net/api/prom/push
   GRAFANA_CLOUD_PROMETHEUS_USER=123456
   GRAFANA_CLOUD_API_KEY=glc_...
   GRAFANA_URL=https://<stack>.grafana.net/d/codequill
   ```
   Lần deploy sau (hoặc `bash remote-deploy.sh --restart`) sẽ chạy thêm container `alloy`. Nếu thiếu các giá trị này, đừng bật profile `metrics`: container lỗi sẽ làm `up --wait` thất bại và deploy bị rollback.
4. Trong Grafana: **Dashboards** → **New** → **Import** → tải `deploy/grafana/codequill-dashboard.json`, chọn data source Prometheus của stack.
5. Kiểm tra metrics không lộ ra Internet: `curl -s -o /dev/null -w "%{http_code}" https://DOMAIN/api/v1/actuator/prometheus` phải trả `404`.

## 11. Chi phí tham khảo (ap-southeast-1, on-demand)

| Tài nguyên | Ước tính / tháng |
|---|---|
| EC2 t3.small + 30 GiB gp3 | khoảng 20 USD |
| RDS db.t4g.micro Single-AZ + 20 GiB | khoảng 15–18 USD |
| Elastic IP (IPv4 public) | khoảng 3.6 USD |
| S3, data transfer | tuỳ lưu lượng, thường dưới vài USD lúc đầu |

Đây chỉ là con số tham khảo; giá thật có thể khác. Kiểm tra bằng [AWS Pricing Calculator](https://calculator.aws/) và tận dụng Free Tier hoặc credits nếu tài khoản còn. Nên đặt **Budget** (Billing → Budgets) để nhận cảnh báo khi vượt mức.
