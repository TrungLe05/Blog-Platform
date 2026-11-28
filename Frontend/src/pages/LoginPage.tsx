import { useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { AlertCircle, Eye, EyeOff, Loader2 } from "lucide-react";
import { toast } from "sonner";
import { authApi } from "@/features/auth/api/authApi";
import useAuthStore from "@/features/auth/stores/authStore";
import { userApi } from "@/features/user/api/userApi";
import { AuthShell, Divider, OAuthButtons } from "@/features/auth/components/AuthShell";
import { ResendVerificationButton } from "@/features/auth/components/ResendVerificationButton";
import { apiErrorCode, apiErrorStatus, tooManyRequestsMessage } from "@/shared/api/apiError";
import { useSeo } from "@/shared/lib/seo";

/** ErrorCode.EMAIL_NOT_VERIFIED on the backend */
const EMAIL_NOT_VERIFIED = 2013;
/** ErrorCode.ACCOUNT_SUSPENDED (docs/admin-roadmap.md §1.1) */
const ACCOUNT_SUSPENDED = 2005;
const SUSPENDED_MESSAGE = "This account is suspended. If you think this is a mistake, contact the Codequill team.";

function LoginPage() {
  useSeo({ title: "Sign in", noindex: true });
  const [showPassword, setShowPassword] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [params] = useSearchParams();
  // Google/GitHub sign-in of a suspended account comes back as /login?error=suspended
  const [error, setError] = useState<string | null>(params.get("error") === "suspended" ? SUSPENDED_MESSAGE : null);
  const [needsVerification, setNeedsVerification] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();
  const setAuth = useAuthStore((state) => state.setAuth);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNeedsVerification(false);
    setSubmitting(true);
    try {
      const res = await authApi.login({ email, password });

      if (res.data.result.require2FA) {
        setAuth("", res.data.result.tempToken, null);
        navigate("/auth/2fa-verify-otp-code");
        return;
      }

      setAuth(res.data.result.token, "", null);
      const { data } = await userApi.getMe();
      setAuth(res.data.result.token, res.data.result.tempToken, data.result);

      toast.success("Signed in");
      navigate("/dashboard", { replace: true });
    } catch (err) {
      if (apiErrorStatus(err) === 429) {
        setError(tooManyRequestsMessage(err));
      } else if (apiErrorCode(err) === ACCOUNT_SUSPENDED) {
        setError(SUSPENDED_MESSAGE);
      } else if (apiErrorCode(err) === EMAIL_NOT_VERIFIED) {
        setNeedsVerification(true);
        setError("Confirm your email first: open the link we sent when you signed up.");
      } else {
        // The API answers INVALID_CREDENTIALS for every wrong email or password on purpose.
        setError("Email or password is incorrect.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthShell
      aside={
        <div className="flex flex-col gap-4">
          <p className="font-serif text-[40px] font-bold leading-[1.15] tracking-tight">
            Technical writing, with an editor that helps.
          </p>
          <p className="text-base leading-relaxed text-muted-foreground">
            Write in a calm editor, ask the AI to tighten a paragraph or review your draft before you publish, and talk
            with the writers you follow.
          </p>
        </div>
      }
    >
      <form onSubmit={handleSubmit} className="flex w-full max-w-[380px] flex-col gap-[18px]" noValidate>
        <div className="mb-2 flex flex-col gap-1.5">
          <h1 className="text-[28px] font-bold tracking-tight">Welcome back</h1>
          <p className="text-[15px] text-muted-foreground">Sign in to keep writing.</p>
        </div>

        <OAuthButtons />
        <Divider />

        <label className="field">
          Email
          <input
            type="email"
            className="input h-[46px]"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@company.dev"
            autoComplete="email"
            required
          />
        </label>
        <label className="field">
          Password
          <span className="relative">
            <input
              type={showPassword ? "text" : "password"}
              className="input h-[46px] pr-11"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
            <button
              type="button"
              className="absolute right-2 top-1/2 flex size-8 -translate-y-1/2 items-center justify-center rounded-full text-muted-foreground hover:bg-surface hover:text-foreground"
              onClick={() => setShowPassword(!showPassword)}
              aria-label={showPassword ? "Hide password" : "Show password"}
            >
              {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
            </button>
          </span>
        </label>

        {error && (
          <div role="alert" className="flex items-start gap-2.5 rounded-lg bg-danger-soft px-3.5 py-3 text-[13px] text-danger">
            <AlertCircle size={16} className="mt-px shrink-0" />
            <span className="flex flex-col items-start gap-2">
              {error}
              {needsVerification && <ResendVerificationButton email={email} className="btn btn-outline btn-sm" />}
            </span>
          </div>
        )}

        <button type="submit" className="btn btn-primary btn-lg mt-1" disabled={submitting || !email || !password}>
          {submitting && <Loader2 size={16} className="animate-spin" />}
          Sign in
        </button>
        <p className="text-center text-sm text-muted-foreground">
          New to Codequill?{" "}
          <Link to="/register" className="font-medium text-brand hover:underline">
            Create an account
          </Link>
        </p>
      </form>
    </AuthShell>
  );
}

export default LoginPage;
