# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Git workflow rules (mandatory)

- **Never run `git commit`, `git push`, or open/merge PRs.** The owner does all of that. When a task is done, print:
  - the `git add …` command(s). Use a **single commit** by default; split into groups by area only when a task touches more than ~20 files;
  - a Conventional Commits message for each commit (`fix(blog): …`, `feat(auth): …`);
  - a short PR title and a 1–3 line PR description.
- Each task, e.g. one audit item from `docs/audit-2026-11-25.md`, gets its own branch, `feature/<short-name>`, cut from an up-to-date `develop`. CI only accepts PRs into `develop` from `feature/*`.
- Do one task at a time. Don't switch to or create the next task's branch while the current task's changes are still uncommitted, or the changes will leak into the wrong branch.
- `develop` and `main` are protected: no direct pushes, and PRs need the `CI passed` check.

## Repository layout

Codequill (renamed from BlogAI; the Java package `com.example.blogai`, the database name and browser storage keys such as `blogai-theme` keep the old name) is a blogging platform for IT writers: they write posts with an AI writing assistant, publish them, follow each other, and chat in real time. The repo merges two formerly separate repos, and each half still builds and deploys on its own:

- `Backend/`: Spring Boot 4.0.3 / Java 21 REST + STOMP WebSocket API, PostgreSQL 16, Flyway. Package root `com.example.blogai`.
- `Frontend/`: React 19 + TypeScript + Vite 8 SPA, Tailwind v4, shadcn (base-nova style), Zustand, TipTap editor.
- `Frontend/skills/` holds third-party Stitch/agent design skills (markdown + example scripts). It is **not** application code; ignore it when reasoning about the app.
- `Backend/PROJECT_CONTEXT.md` is a long Vietnamese onboarding doc with the full endpoint table, entity list and env-var list. It is useful but partly stale (it predates `/ai/rewrite` and `/ai/review-prepublish`, and it claims errors use `ErrorCode.httpStatus`, which they don't). Trust the code over it.
- `graphify-out/` (if present, git-ignored) is a generated knowledge graph. It was built **before** the 2026-11-25 package restructure, so rebuild it (`/graphify . --update`) before trusting its paths.
- `docs/audit-2026-11-25.md` lists verified bugs (IDs H-*, M-*) and the planned fix order. Check it before touching auth, blog ownership, or chat.
- `docs/audit-2026-11-28.md` is the production test of codequill.tech plus owner-reported issues (IDs S-*, M-*, U-*, separate from the 25/11 IDs) with a prioritized branch list. Check it before touching user DTOs, auth, the editor's image handling, theme, selects, notifications or the chat list.
- `docs/admin-roadmap.md` is the design of the ADMIN role (account status, audit log, editable AI prompts, AI moderation, admin dashboard, Prometheus/Grafana), the owner's decisions D-1…D-5, and in §7 what is built and what is not. Read it before touching anything under `/admin`, moderation or metrics.
- `docs/seo.md` covers search engines: public read API, sitemap/robots, per-page meta, and the Google Search Console steps.
- `docker-compose.yml` (Postgres + pgAdmin) and `.env` live at the **repo root**. `.env.example` lists the variables.

## Commands

### Backend (run from `Backend/`; start the DB from the repo root)
```bash
docker compose up -d db                # (repo root) Postgres :5432 admin/admin db BlogAI; add pgadmin for :8081
./mvnw spring-boot:run                 # dev profile, http://localhost:8082/api/v1, Swagger at /api/v1/swagger-ui
./mvnw clean package -DskipTests       # what the Dockerfile runs
./mvnw test                            # unit + MockMvc integration tests (needs DB + env vars)
./mvnw test -Dtest=AuditRegressionFlowTest   # one class; -Dtest=Class#method for one test
```
Surefire runs tests with `-Duser.timezone=UTC` (set in `pom.xml`), because Postgres 16 rejects the `Asia/Saigon` zone name and tests don't go through `main()`, which is where the app sets UTC. The context starts with dummy values for all env vars; S3 credentials are only resolved on the first upload.

Test layout:
- Plain Mockito unit tests: `*ServiceTest`, `BlogHtmlSanitizerTest`, `TotpServiceTest`.
- `@SpringBootTest` + MockMvc flows that need Postgres: `AuthSessionFlowTest`, `AuditRegressionFlowTest`.
- Each regression test names the audit ID it covers.
- `admin.AdminFlowTest` and `moderation.ModerationFlowTest` (model mocked with `@MockitoBean AIProviderService`) cover docs/admin-roadmap.md. Surefire sets `app.moderation.enabled=false` for every test so nothing calls OpenRouter; a test that needs moderation turns it on in `@SpringBootTest(properties = …)`. To act as an admin, a test logs in first, then sets `role = ADMIN` and `totpVerified = true` in the DB (with 2FA on, login would ask for a code).

Spring does not read `.env` by itself. The IntelliJ run config (`Backend/.run/BlogAIApplication.run.xml`) loads `$PROJECT_DIR$/.env` through the EnvFile option. From a shell, export the variables first: `JWT_SECRET`, `OPENROUTER_API_KEY`, `AWS_S3_BUCKET`/`AWS_REGION`/`AWS_ACCESS_KEY_ID`/`AWS_SECRET_ACCESS_KEY` (optional `AWS_S3_PUBLIC_URL`, `AWS_S3_ENDPOINT`), `GOOGLE_CLIENT_ID`/`_SECRET`, `GITHUB_CLIENT_ID_DEV`/`GITHUB_CLIENT_SECRET_DEV`, and optionally `FRONTEND_URL` (default `http://localhost:5173`).

### Frontend (run from `Frontend/`)
```bash
npm install
npm run dev        # Vite on :5173
npm run build      # tsc -b && vite build (type errors fail the build; strict + noUnusedLocals/Parameters)
npm run lint       # eslint flat config
```
There is no frontend test runner. `npm run lint` must report 0 errors (CI gate); warnings are tolerated. `Frontend/.env` must define `VITE_API_BASE_URL` including the context path, e.g. `http://localhost:8082/api/v1`. Axios, SockJS (`/ws`) and the OAuth2 redirects (`/oauth2/authorization/{google|github}`) are all built from it.

### CI
`.github/workflows/ci.yml` runs on PRs into `develop` (source must be `feature/*`) and into `main` (source must be `develop`, same repo). The jobs live in the reusable `checks.yml` (also called by CD):
- `backend`: `./mvnw verify` against a Postgres service, with placeholder env values. `OPENROUTER_API_KEY` must be at least 10 characters, otherwise `AIProviderService.init()` crashes.
- `frontend`: `npm ci`, `npm run lint`, `npm run build`.

The aggregate `CI passed` job is the check both rulesets (`protect-develop`, `protect-main`) require; it also fails for any other source branch, so a PR into `main` would wait forever if `ci.yml` stopped triggering on `main`. ESLint must stay at 0 errors; warnings are allowed. `Frontend/skills/` is excluded from lint.

### Deployment (CD)
`.github/workflows/cd.yml` delivers to one EC2 host; the full AWS setup (VPC, RDS, EC2, IAM role, GitHub secrets) is in `docs/deploy-aws.md`.
- Runs on push to `main` or by hand (`ref`, `skip_checks`): `prepare` → `checks` (reusable `checks.yml`) → `build` (pushes `ghcr.io/<owner>/codequill-backend` and `codequill-frontend`, tagged with the 12-char SHA and `latest`) → `deploy` (environment `production`, approval gate) → smoke test of `PUBLIC_URL`.
- `deploy/deploy.sh` (runner) copies `deploy/docker-compose.prod.yml` and `deploy/remote-deploy.sh` to `/opt/codequill` over SSH and runs the latter, which pulls, runs `docker compose up --wait`, and rolls back to `release.env.previous` if the release is not healthy. The server's `/opt/codequill/.env` (template `deploy/production.env.example`) holds the app secrets; it is never written by CI.
- Stack: `web` = `Frontend/Dockerfile` (Vite build baked into Caddy; `Frontend/Caddyfile` serves the SPA, proxies `/api/*` to `backend:8080`, gets Let's Encrypt certificates for `SITE_ADDRESS`) and `backend` = `Backend/Dockerfile` (prod profile, `forward-headers-strategy: framework` behind Caddy). The database is Amazon RDS; S3 access comes from the instance's IAM role. Site and API share one origin, so `VITE_API_BASE_URL` is `${PUBLIC_URL}/api/v1` at image build time.
- Prod disables springdoc (`application-prod.yaml`), and `SecurityConfig` only makes the swagger paths public while it is on. Caddy sends `X-Frame-Options: DENY` and a `Content-Security-Policy-Report-Only` for the SPA; switch it to enforcing once the console shows no violations. The STOMP endpoint uses the same `ALLOWED_ORIGINS` as CORS.
- Metrics: `/actuator/prometheus` (Micrometer, tag `application=codequill`) is in `PUBLIC_ENDPOINTS` but Caddy answers 404 for `/api/v1/actuator/*` except health, and the backend port is not published, so only containers on the compose network reach it. The optional `alloy` service (profile `metrics`, config inline in the compose file) scrapes it and pushes to Grafana Cloud (`GRAFANA_CLOUD_*` in the server `.env`). The dashboard to import is `deploy/grafana/codequill-dashboard.json`. Custom metrics are named `codequill.*`; keep the dashboard in sync when renaming one.
- The admin Metrics tab (`/admin?tab=metrics`) draws the same panels without Grafana: `metrics.MetricsRecorder` samples the MeterRegistry every `app.metrics.sample-interval` (30 s) into memory for `app.metrics.retention` (24 h, lost on restart), `metrics.MetricsQueryService` serves `GET /admin/metrics` with filters (range, uri, method, status class, AI feature, `includeInternal`). The recorder only reads the meter names listed in its `TIMERS`/`COUNTERS`/`GAUGES`; add a new metric there too.
- The container healthcheck and the smoke test use `/api/v1/actuator/health`, which is in `PUBLIC_ENDPOINTS` and reports DOWN when the database is unreachable.

## Backend architecture

Code is organized by feature under `com.example.blogai`. Business modules are `auth`, `twofactor`, `user`, `blog`, `tag`, `follow`, `chat`, `ai`, `moderation`, `admin` and `metrics`. In each module, the controller, service, Spring Data repository and MapStruct mapper (`componentModel = "spring"`) sit at the package root; JPA entities and their enums go in `entity/`, and request/response DTOs and WebSocket payloads in `dto/`. Cross-cutting packages:
- `common.{exception,response,validation,config}`: `AppException`/`ErrorCode`/`GlobalExceptionHandler`, `ApiResponse`/`PagedResponse`, `@ValidImage`, Swagger.
- `security` (`SecurityConfig`, `CorsConfig`), `security.jwt` (filter, `JwtService`, token blacklist), `security.oauth2`.
- `storage` (AWS S3: `S3Config`, `S3StorageService`) and `realtime` (STOMP config and interceptor, `WebSocketService`, `NotificationPayload`).

New features get their own package with the same layout. Package names are all lowercase. Modules may use each other's repositories and entities (e.g. `blog` uses `user.UserRepository`).

Conventions you'll see everywhere:
- Classes use `@RequiredArgsConstructor` + `@FieldDefaults(level = PRIVATE, makeFinal = true)`. Fields injected with `@Value` need `@NonFinal`.
- Controllers return `ApiResponse.<T>builder().result(...).build()` (`{code, message, result}`). Mappings omit `/api/v1`, which is `server.servlet.context-path`.
- Anything that shows **another** user (blog author, search, followers, chat participant, `GET /users/{id}`) returns `user.dto.PublicUserResponse` (id, fullName, avatarUrl, following) through `UserMapper.toPublicResponse`; only `/auth/me` and the admin list return `UserResponse` with email and role. User search matches the full name only. Frontend: `PublicUser` vs `User` in `features/user/types/user.types.ts`.
- The current user comes from `@AuthenticationPrincipal User user`. `User` implements `UserDetails`, and `getUsername()` returns the UUID string, not the email.
- Errors: `throw new AppException(ErrorCode.X)`. `GlobalExceptionHandler` answers with the code's own `httpStatus` and a `{code, message}` body.
  - **401 means "session invalid"**: the frontend refreshes the token on 401, so use 400/403 for business errors such as a wrong current password.
  - Bean-validation messages should be `ErrorCode` enum names; unknown messages fall back to `INVALID_REQUEST`.
  - `@PreAuthorize` denials return 403; unexpected exceptions return 500 and are logged.
- Schema changes go in a new `src/main/resources/db/migration/V{n+1}__*.sql`. Dev runs Hibernate `ddl-auto: validate`, so entities must match the migrations. Prod also uses `validate` (still with `validate-on-migrate: false`).
- Both Jackson 2 (`com.fasterxml`) and Jackson 3 (`tools.jackson`, used in `AIProviderService`) are on the classpath. Check which one a file imports before editing.
- The project is pure Java; the unused Kotlin plugin and dependencies were removed. Lombok must stay ahead of MapStruct in `annotationProcessorPaths`, and both paths carry explicit versions.

### Auth
- Tokens are HS256 JWTs minted by `JwtService` with Nimbus. A `tokenType` claim (`ACCESS` | `REFRESH` | `TEMP_2FA`) separates them, and every verify also checks the `invalidated_tokens` blacklist (filled on logout).
- `JwtAuthFilter` (placed before `UsernamePasswordAuthenticationFilter`) accepts only `ACCESS` tokens, loads the `User` and sets it as principal. The `oauth2ResourceServer` config is commented out. `PUBLIC_ENDPOINTS` lives in `SecurityConfig`.
- Login with 2FA enabled, local or OAuth2, returns a `tempToken`; OAuth2's `/auth/oauth2/exchange` answers `{require2FA, tempToken}`. The client then calls `/auth/login/verify-otp`.
  - The temp token is valid for 300s, is single-use, and is revoked after 5 wrong codes.
  - `TotpService.verifyAndConsume` accepts ±1 time step and stores `users.totp_last_used_step`, so codes can't be replayed. Use it for every OTP check.
  - `RecoveryCodeService` handles recovery codes.
- Login failures always return `INVALID_CREDENTIALS`; don't reveal whether the email exists.
- Local sign-ups must confirm their email (`users.email_verified`, V26). `EmailVerificationService` stores the SHA-256 of a single-use 24 h token and mails `{FRONTEND_URL}/verify-email?token=…` through `mail.MailSender` (`app.mail.provider`: `log` writes it to the log, `ses` uses Amazon SES). Login checks the password first, then answers `EMAIL_NOT_VERIFIED` (403). `POST /auth/verify-email` and `/auth/resend-verification` are public; resend always answers 200. OAuth2 users are verified by the provider; existing accounts were marked verified by the migration.
- `security.ratelimit.AuthRateLimiter` (in memory, one instance) limits login per email and per IP, register per IP and resend per email (`app.rate-limit.*`); over the limit it throws `RateLimitExceededException` → **429** + `Retry-After`. The client IP is `request.getRemoteAddr()` (filled from X-Forwarded-For in prod). Flow tests that register many users set `app.rate-limit.enabled=false`, and must mark their users verified.
- Admin-only endpoints use `@PreAuthorize("hasRole('ADMIN')")` (`@EnableMethodSecurity` is on): `GET /users`, `POST /tags`, and everything under `/admin/**` (package `admin`). `/admin/**` has three gates: `hasRole('ADMIN')` in `SecurityConfig`, `@PreAuthorize` on each controller class, and `AdminAccessInterceptor`, which answers `ADMIN_2FA_REQUIRED` (1009) to an admin without 2FA. Admins cannot act on their own account or another admin's. The first admin is created at startup by `common.config.ApplicationInitConfig` (an `ApplicationRunner`) from `app.init.admin.{email,password,full-name}` = `ADMIN_EMAIL`/`ADMIN_PASSWORD`/`ADMIN_FULL_NAME` (empty = skip; password 12+ chars): email already verified, never re-sets an existing password, only promotes an existing account whose email is verified. It still has to turn on 2FA to open `/admin`. Every admin action calls `AdminAuditService.record` inside the action's transaction (`Propagation.MANDATORY`); `admin_audit_log` is never updated or deleted.
- Account status (`users.status`: `ACTIVE|WARNED|SUSPENDED`, set by admins): `user.AccountAccess` is checked on login, verify-otp, refresh, the OAuth2 success handler, `JwtAuthFilter` and the STOMP interceptor. Suspending sets `tokens_valid_after`, so tokens issued before it (iat, whole seconds) stop working at once. Suspended login answers `ACCOUNT_SUSPENDED` (2005, 403).
- OAuth2 (Google/GitHub): `CustomOAuth2UserService` upserts the user. `OAuth2AuthenticationSuccessHandler` stores the tokens in the in-memory, single-use, 30s `OAuthExchangeStore` and redirects to `{FRONTEND_URL}/oauth2/callback?code=…`. The frontend exchanges the code at `POST /auth/oauth2/exchange`, which returns the access token in the body and sets the refresh token as an httpOnly `SameSite=None` cookie.
- The refresh token never appears in a response body. Every login path (login, verify-otp, OAuth2 exchange, refresh) writes it to the httpOnly cookie through `auth.RefreshTokenCookie`, and `POST /auth/refresh-token` rotates it. `POST /auth/logout` is public and never fails: it blacklists whichever access/refresh tokens it receives and clears the cookie.
- Visitors (and search engines) read without signing in: `SecurityConfig.PUBLIC_READ_ENDPOINTS` makes **GET only** `/blogs`, `/blogs/related`, `/blogs/{uuid}`, the tag lists and `/seo/*` public. The story path matches a UUID only, so `/blogs/draft|publish|author` stay private; drafts and hidden stories still answer 404. Controllers on these paths must accept a null `@AuthenticationPrincipal`. `seo.SeoService` builds `sitemap.xml` (public stories, from `app.frontend-url`) and `robots.txt`; Caddy rewrites `/sitemap.xml` and `/robots.txt` to them.
- Unauthenticated API calls get JSON `401` (code 1002) from the entry point in `SecurityConfig`, not a 302 to the OAuth login page; the axios interceptor relies on that 401 to refresh. `PUBLIC_ENDPOINTS` lists each public `/auth/...` path explicitly.
- Frontend `authStore.logout()` also disconnects the STOMP client. `AuthSessionFlowTest` covers this whole flow against the real filter chain.

### AI assistant
`AIController` (`/ai/*`) → `AIService` (prompt construction) → `AIProviderService` (a single OkHttp call to OpenRouter `chat/completions`, model `openrouter.model`, default `deepseek/deepseek-v4-flash`, key `openrouter.api.key`; each call is timed as `codequill.ai.requests`).
- Every prompt is **guidance + output contract + data**. The guidance is admin-editable: `ai.AiPromptKey` lists the keys and their defaults, `AiPromptService` returns the admin's text (`ai_prompts`) or the default, cached in memory, with history in `ai_prompt_history`. The contract (JSON shape, length limits) is a constant in `AIService` and is never stored, because the code parses the reply. The `system` key is sent as the system message of every call. Adding a prompt means a new enum constant and its contract, not a DB row.
- `generate-titles`, `review-prepublish` and moderation expect strict JSON back (a ```json fence is stripped) and parse it with Jackson. A reply that does not parse surfaces as `AI_REPLY_INVALID` (502).
- `rewrite` switches on `instruction` (`improve|shorten|expand|grammar|tone:formal|tone:casual|tone:professional`) and appends a length limit per `fieldType` (`title|summary|content`). The frontend list of allowed actions is `Frontend/src/shared/constants/aiActions.ts`; keep the two sides in sync.
- `review-prepublish` scores readability, SEO, engagement and summary quality (0–100 plus one suggestion each) into `AIPrePublishReviewResponse`.
- Request DTOs remove TipTap HTML (`getCleanContent()`), and inputs are truncated (2000–4000 chars) before they go into a prompt.

### Blogs and media
- Create and update endpoints take `multipart/form-data`. The cover file goes in the field named `coverImageUrl`, and tags are repeated `tags` fields.
- `HtmlImageProcessor` (Jsoup) finds base64 `<img>` tags in the content, uploads them to S3 under `blogs/{blogId}/images` and rewrites their `src`. `S3StorageService` owns the key layout (`avatars/{userId}/`, `blogs/{blogId}/cover/`, `blogs/{blogId}/images/`, `chat_files/{conversationId}/{uuid}/{name}`), serves files from `storage.s3.public-url` (default `https://{bucket}.s3.{region}.amazonaws.com`, so the bucket needs public `s3:GetObject`), and deletes a blog's prefix together with the blog. `isOwnUrl` decides what may be deleted, proxied by `/messages/download`, or sent as a chat attachment.
- Views are deduplicated per user (`BlogView`), likes toggle (`BlogLike`), and tags join through `BlogTag` with composite keys.
- Moderation (`moderation` package): `blogs.moderation_state` (`NONE|PENDING|FLAGGED|HIDDEN|CLEARED`) is separate from `blogs.status`. Publishing, or saving a published story, calls `ModerationService.requestCheck` in the same transaction; after commit `ModerationWorker.check` (`@Async`) sends the text to the model (prompt key `moderation`) and stores a `moderation_reports` row. Unchanged text (SHA-256 in `moderated_hash`) is not sent again; failed calls stay `PENDING` and `ModerationScheduler` (`@EnableScheduling`) retries them. The model may only flag a story or, with `app.moderation.auto-hide`, hide it; it never touches accounts.
  - **Every public blog query must leave out `HIDDEN`** (`findPublicFeed`, `…AndModerationStateNot…`, the related-tags query, `findVisibleBlog`); a hidden story behaves like a draft for everyone but its author. `moderationState` is only filled in `BlogResponse` for the author (the mapper ignores it).
  - Moderation state changes go through the `@Modifying(clearAutomatically = true)` update queries, never `save(blog)`, so the async check cannot overwrite an edit or bump `updated_at`.
  - Readers report a story (`POST /blogs/{id}/report`, once each, `reports-to-flag` reports → `FLAGGED`); the author of a hidden story appeals once (`POST /blogs/{id}/appeal`).
- Tags are free-form and stored once in a normalized spelling (`tag.TagNames.normalize`: lowercase ASCII, accents dropped, `[a-z0-9+#.]` joined by hyphens, so "Spring Boot" is `spring-boot`; the DB enforces it with `chk_tags_normalized`). The frontend `features/blog/utils/tagName.ts` and migration V25 apply the same rules; keep all three in sync.
  - Saving a blog normalizes its tags, allows at most 5 (`TAG_LIMIT_EXCEEDED`), and creates unknown ones as free tags with no group (`TagRepository.insertIfAbsent`). Curated tags have a `group_name` shown on Explore; only admins add those (`POST /tags`).
  - `GET /tags/suggest?q=&limit=` returns prefix matches first, then substring matches, ordered by published post count; with an empty `q` it returns popular tags. The editor's `features/editor/components/TagInput` combobox uses it.
- `BlogHtmlSanitizer` (Jsoup) mirrors the editor's extensions. The only iframe it keeps is a YouTube embed player (`youtube.com`/`youtube-nocookie.com` `/embed/…`, see `YOUTUBE_EMBED`), and on `<code>`/`<pre>` it keeps only the `language-xxx` class. The frontend `sanitizeHtml` (DOMPurify) applies the same iframe rule.

### Realtime (STOMP over SockJS at `/ws`)
- `WebSocketAuthInterceptor` checks the `Authorization: Bearer` header of the STOMP CONNECT frame (ACCESS tokens only) and sets the principal. User destinations are keyed by user UUID.
- Server pushes go through `WebSocketService.sendToUser(userId, dest, payload)` to two queues:
  - `/queue/messages` carries `ChatMessagePayload` with type `NEW_MESSAGE | TYPING | STOP_TYPING | READ`.
  - `/queue/notifications` carries `NotificationPayload` with type `FOLLOW | CHAT_UNLOCKED | CHAT_SETUP_FAILED | NEW_MESSAGE`.
- Sending a message is plain HTTP (`POST /messages/{conversationId}`). `MessageService` saves it, then pushes to the receiver. Only typing indicators come in over STOMP (`/app/typing` → `TypingController`).
- Chat needs a **mutual follow**, checked both when opening a conversation and on every send.
  - When `FollowService.follow` detects a mutual follow, it registers an `afterCommit` hook that calls `AsyncConversationService.createConversationAndNotify` (`@Async`; `@EnableAsync` is set on the application class). That method creates the conversation and sends `CHAT_UNLOCKED` to both users.
  - `ConversationService.createIfNotExists` is race-safe: the insert runs in a `REQUIRES_NEW` transaction, and a unique-index conflict re-reads the existing row.
- All per-conversation endpoints go through `MessageService.requireParticipant`: read, mark read, upload, and typing. The typing receiver is derived on the server.
- Attachments must be files in our bucket (`S3StorageService.isOwnUrl`). Uploads accept only the extensions the UI offers, and no SVG.
- Message history uses cursor pagination (`?limit=&before=`, limit capped at 100). `/messages/download` streams files from our cloud only.
- STOMP CONNECT without a valid ACCESS token is rejected. Frontend `websocketStore.connect(token)` reconnects when the token changes.

## Frontend architecture

- Layers, each importing only from the layers after it: `src/app` (App, router, `routes/ProtectedRoute`, `layouts/{Layout,Header,Footer}`) → `src/pages` (route components) → `src/features/*` → `src/shared`.
  - Features: `auth`, `blog` (reading/explore), `editor` (RichEditor, AI toolbar, pre-publish review, `api/aiApi.ts`, `constants/aiActions.ts`), `dashboard` (layout, `components/{profile,settings/{controls,sections},stats}`, `views/`), `messages`, `notifications`, `user`. Each feature has `api/ components/ hooks/ stores/ types/ utils/` as needed.
  - `shared`: `api/` (axiosClient, apiError, `types.ts` with `ApiResponse`), `realtime/websocketStore.ts`, `components/{ui,common}`, `hooks/`, `lib/`.
  - The one allowed `shared` → `features` import is axiosClient reading the token from `features/auth/stores/authStore`. Don't add more; a widget that needs feature state belongs in that feature.
  - Use the `@/` alias (→ `src`) for every non-sibling import. shadcn's `components.json` points at `@/shared/components/ui`.
- Routing is in `src/app/router.tsx`. The reading pages (home, Explore, story, 404) are in the main bundle; every other page is `React.lazy` so a reader from a search result does not load the editor, chat or admin code. Each page calls `useSeo` (`shared/lib/seo.ts`) for its title, description, canonical, Open Graph and, on a story, `BlogPosting` JSON-LD; private pages pass `noindex`.
- Routing details: `/admin` sits behind `ProtectedRoute` + `AdminRoute` (role check only; the backend decides) and is `pages/AdminPage` with `?tab=overview|metrics|moderation|users|prompts|audit`; its views and API are in `features/admin`. Readers' report and authors' appeal live in `features/blog` (`api/reportApi.ts`, `ReportStoryDialog`, `ModerationNotice`).
- `/dashboard`, `/messages` and `/user/:userId` sit behind `ProtectedRoute`, which waits for Zustand persist hydration and opens the WebSocket connection once an access token and user exist.
- HTTP goes through `src/shared/api/axiosClient.ts` (`withCredentials: true`). It adds the bearer token except on `NO_AUTH_HEADER_PATHS`. A 401 for a visitor with no access token is just rejected (no refresh, no redirect), so public pages must not depend on private calls. On a 401 with a session it queues concurrent requests, calls `/auth/refresh-token` (reading `data.result.token`), and on failure logs out and redirects to `/login`. Every API module returns `ApiResponse<T>`, so the payload is in `res.data.result`.
- State: `authStore` (persisted to localStorage as `auth-storage`: accessToken, tempToken, user) and `shared/realtime/websocketStore` (a module-level STOMP `Client` singleton, the notification list with merged NEW_MESSAGE counts, and `chatMessageQueue`). `useChatSocket` drains `chatMessageQueue` one payload at a time and routes each one to the open conversation.
- The dashboard is one page whose views switch on `?view=write|stats|profile|settings`; editing uses `?editId=<blogId>`. `WriteView` owns the editor state.
  - Every change is copied to localStorage (`features/dashboard/utils/localDraft.ts`, key `codequill-draft:{userId}:{blogId|new}`) so a refresh restores it silently (no toast); a local copy that differs from the server version wins over it. The cover File cannot be kept locally.
  - After every server save, `adoptUploadedImages` swaps the pasted base64 images for the S3 URLs from the response (`utils/uploadedImages.ts`), and `BlogService.updateBlog` deletes `blogs/{id}/images/` objects the saved HTML no longer references (after commit), so autosave never re-uploads an image.
  - Drafts autosave to the server through `useAutosave` (3 s debounce, `PUT /blogs/{id}`) once title, summary and content are filled; a new story starts autosaving after its first "Save draft". Published stories are never autosaved. The status line next to the tabs shows Saving / Saved / Kept on this device.
- `useAIToolbar` drives the floating AI toolbar (`AIFloatingToolbar`: position: fixed, its bottom anchored just above the selection, nudged inside the window, no overflow on the row so the Tone menu is never clipped; the menu flips below near the top of the window) in two modes: `tiptap`, which replaces a ProseMirror range, and `plain` for controlled inputs/textareas, where it computes the new string and calls `onChange` instead of mutating the DOM. `usePrePublishReview` with `AIPrePublishReviewPanel` shows the AI score before publishing.
- `RichEditor` (TipTap) = StarterKit without its code block + `CodeBlockLowlight` (node view `CodeBlockView` with a language picker; languages in `features/editor/lib/codeLanguages.ts`, stored as `class="language-xxx"`), `Youtube` (from a link or YouTube's `<iframe>` embed code, in `VideoDialog` or pasted into the text; `features/editor/lib/videoEmbed.ts` extracts the src and keeps the start time), Image, Link, Underline, TextAlign. The divider is a plain `<hr>` that `.prose-content` draws as "· · ·" (the rule overrides preflight's `height: 0` so the dots show). Inserting a divider or video while in a code block exits the block first (`leaveCodeBlock`). Links and videos are added through `EditorInsertDialogs` (`LinkDialog`, `VideoDialog` with a thumbnail preview), not `window.prompt`. Toolbar buttons cancel `mousedown` (to keep the selection) and act on `click`, so a dialog they open is not closed by the same click.
- Published HTML is rendered through `shared/components/common/RichContent` (sanitize + `highlight.js/lib/common` on `pre code`); syntax colours are the `--code-*` tokens in `index.css`.
- Styling: Tailwind v4 through `@tailwindcss/vite`, class-based dark mode (`@custom-variant dark`). The look is a minimal, reading-first design (Figma file "BlogAI Redesign"): Source Serif 4 for titles and article text, Inter for the UI, one green accent (`brand`) for actions and AI. Toasts use `sonner`.
  - Colours are semantic tokens defined once in `src/index.css` (light and `.dark`) and used through Tailwind names: `bg-background`, `bg-surface`, `text-muted-foreground`, `border-border`, `bg-brand`, `text-danger`… Don't hard-code hex values in components.
  - Building blocks in `@layer components`: `.btn` + `.btn-primary|brand|outline|outline-strong|ghost|danger` (+ `.btn-sm|lg`), `.icon-btn`, `.input`/`.field`/`.field-error`, `.chip`/`.chip-active`, `.panel`, `.tabs`/`.tab` (state via `aria-selected`/`aria-current`), `.eyebrow`. `.prose-content` styles published HTML and the TipTap editor.
  - Dropdowns use `shared/components/ui/select` (`Select`, on Base UI), never a native `<select>`.
  - The theme is stored per account (`blogai-theme:{userId}`, guests `blogai-theme`) by `shared/lib/theme.ts`; `public/theme-init.js` applies it before first paint (kept out of `index.html` so the CSP needs no inline script). `authStore` re-applies it on login, user change and logout.
  - Shared components: `shared/components/common/{Avatar,Logo,LoadingSpinner}` (`Logo` exports the ink-drop-on-stack `LogoMark`, kept in sync with `public/favicon.svg`; the tile colour is the `--logo-tile` token); blog lists use `features/blog/components/{BlogListItem,BlogCard,BlogCardMini}` and `features/blog/utils/blogFormat.ts`; sign-in pages use `features/auth/components/AuthShell`.
