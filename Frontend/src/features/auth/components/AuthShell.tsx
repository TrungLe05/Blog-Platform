import Logo from "@/shared/components/common/Logo";
import { authApi } from "@/features/auth/api/authApi";
import { FcGoogle } from "react-icons/fc";
import { FaGithub } from "react-icons/fa";

/** Two-column layout for sign-in and sign-up: a quiet brand panel and the form. */
export function AuthShell({
  aside,
  children,
}: {
  aside: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <div className="flex min-h-screen flex-wrap bg-background text-foreground">
      <aside className="hidden flex-[1_1_420px] flex-col justify-between gap-12 bg-surface px-14 py-12 lg:flex">
        <Logo className="text-[28px]" />
        <div className="max-w-[440px]">{aside}</div>
        <span className="text-[13px] text-muted-foreground">
          © {new Date().getFullYear()} BlogAI
        </span>
      </aside>
      <main className="flex flex-[1_1_480px] flex-col items-center justify-center px-6 py-12">
        <Logo className="mb-10 text-[26px] lg:hidden" />
        {children}
      </main>
    </div>
  );
}

/** Google and GitHub sign-in buttons. `compact` puts them side by side with short labels. */
export function OAuthButtons({ compact = false }: { compact?: boolean }) {
  return (
    <div
      className={compact ? "flex flex-wrap gap-2.5" : "flex flex-col gap-4.5"}
    >
      <button
        type="button"
        onClick={authApi.loginWithGoogle}
        className="btn btn-outline btn-lg flex-1 py-3"
      >
        <FcGoogle size={24}  />
        {compact ? "Google" : "Continue with Google"}
      </button>
      <button
        type="button"
        onClick={authApi.loginWithGithub}
        className="btn btn-outline btn-lg flex-1 py-3"
      >
        <FaGithub size={24} />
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
