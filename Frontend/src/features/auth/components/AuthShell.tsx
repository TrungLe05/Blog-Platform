import Logo from "@/shared/components/common/Logo";
import { authApi } from "@/features/auth/api/authApi";

/** Two-column layout for sign-in and sign-up: a quiet brand panel and the form. */
export function AuthShell({ aside, children }: { aside: React.ReactNode; children: React.ReactNode }) {
  return (
    <div className="flex min-h-screen flex-wrap bg-background text-foreground">
      <aside className="hidden flex-[1_1_420px] flex-col justify-between gap-12 bg-surface px-14 py-12 lg:flex">
        <Logo className="text-[26px]" />
        <div className="max-w-[440px]">{aside}</div>
        <span className="text-[13px] text-muted-foreground">© {new Date().getFullYear()} Codequill</span>
      </aside>
      <main className="flex flex-[1_1_480px] flex-col items-center justify-center px-6 py-12">
        <Logo className="mb-10 text-[24px] lg:hidden" />
        {children}
      </main>
    </div>
  );
}

function GoogleIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
      <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
      <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
      <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" />
      <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" />
    </svg>
  );
}

function GithubIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path d="M12 1a11 11 0 0 0-3.48 21.44c.55.1.75-.24.75-.53v-1.86c-3.06.67-3.71-1.47-3.71-1.47-.5-1.28-1.22-1.62-1.22-1.62-1-.68.08-.67.08-.67 1.1.08 1.68 1.13 1.68 1.13.98 1.69 2.58 1.2 3.21.92.1-.71.38-1.2.7-1.47-2.44-.28-5.01-1.22-5.01-5.44 0-1.2.43-2.18 1.13-2.95-.11-.28-.49-1.4.11-2.92 0 0 .92-.3 3.02 1.13a10.5 10.5 0 0 1 5.5 0c2.1-1.42 3.02-1.13 3.02-1.13.6 1.52.22 2.64.11 2.92.7.77 1.13 1.75 1.13 2.95 0 4.23-2.58 5.16-5.03 5.43.4.34.75 1.01.75 2.04v3.02c0 .29.2.64.76.53A11 11 0 0 0 12 1z" />
    </svg>
  );
}

/** Google and GitHub sign-in buttons. `compact` puts them side by side with short labels. */
export function OAuthButtons({ compact = false }: { compact?: boolean }) {
  return (
    <div className={compact ? "flex flex-wrap gap-2.5" : "flex flex-col gap-2.5"}>
      <button type="button" onClick={authApi.loginWithGoogle} className="btn btn-outline btn-lg flex-1">
        <GoogleIcon />
        {compact ? "Google" : "Continue with Google"}
      </button>
      <button type="button" onClick={authApi.loginWithGithub} className="btn btn-outline btn-lg flex-1">
        <GithubIcon />
        {compact ? "GitHub" : "Continue with GitHub"}
      </button>
    </div>
  );
}

export function Divider({ label = "or" }: { label?: string }) {
  return (
    <div className="flex items-center gap-3 text-[13px] text-muted-foreground">
      <span className="h-px flex-1 bg-border" />
      {label}
      <span className="h-px flex-1 bg-border" />
    </div>
  );
}
