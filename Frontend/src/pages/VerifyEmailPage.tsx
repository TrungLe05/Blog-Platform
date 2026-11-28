import { useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { CheckCircle2, Loader2, MailWarning } from "lucide-react";
import { authApi } from "@/features/auth/api/authApi";
import { AuthShell } from "@/features/auth/components/AuthShell";
import { extractApiError } from "@/shared/api/apiError";
import { useSeo } from "@/shared/lib/seo";

/** Opened from the confirmation email: /verify-email?token=… (audit 28/11 S-3). */
function VerifyEmailPage() {
  useSeo({ title: "Confirm your email", noindex: true });
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [state, setState] = useState<"checking" | "done" | "failed">(token ? "checking" : "failed");
  const [message, setMessage] = useState(token ? "" : "This link is missing its code.");
  const sent = useRef(false);

  useEffect(() => {
    // the token is single use, so StrictMode's second effect run must not send it again
    if (!token || sent.current) return;
    sent.current = true;
    authApi
      .verifyEmail(token)
      .then(() => setState("done"))
      .catch((e) => {
        setMessage(extractApiError(e));
        setState("failed");
      });
  }, [token]);

  return (
    <AuthShell
      aside={
        <p className="font-serif text-[40px] font-bold leading-[1.15] tracking-tight">
          One last step before you write.
        </p>
      }
    >
      <div className="flex w-full max-w-[380px] flex-col items-start gap-4" role="status" aria-live="polite">
        {state === "checking" && (
          <>
            <Loader2 size={28} className="animate-spin text-muted-foreground" />
            <h1 className="text-[28px] font-bold tracking-tight">Confirming your email…</h1>
          </>
        )}
        {state === "done" && (
          <>
            <CheckCircle2 size={32} className="text-brand" />
            <h1 className="text-[28px] font-bold tracking-tight">Email confirmed</h1>
            <p className="text-[15px] text-muted-foreground">Your account is ready. Sign in to start writing.</p>
            <Link to="/login" className="btn btn-primary btn-lg mt-2">
              Sign in
            </Link>
          </>
        )}
        {state === "failed" && (
          <>
            <MailWarning size={32} className="text-danger" />
            <h1 className="text-[28px] font-bold tracking-tight">We could not confirm this link</h1>
            <p className="text-[15px] text-muted-foreground">
              {message} Links work once and expire after 24 hours. Sign in with your email and password to get a
              new one.
            </p>
            <Link to="/login" className="btn btn-primary btn-lg mt-2">
              Go to sign in
            </Link>
          </>
        )}
      </div>
    </AuthShell>
  );
}

export default VerifyEmailPage;
