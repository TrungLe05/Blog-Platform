import { authApi } from "@/features/auth/api/authApi";
import { userApi } from "@/features/user/api/userApi";
import useAuthStore from "@/features/auth/stores/authStore";
import React, { useRef, useState, useEffect, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "sonner";
import { ShieldCheck, Loader2, Key } from "lucide-react";
import Logo from "@/shared/components/common/Logo";
import { useSeo } from "@/shared/lib/seo";

const TwoFactorPage: React.FC = () => {
  useSeo({ title: "Two-factor sign-in", noindex: true });
  const [mode, setMode] = useState<"otp" | "recovery">("otp");

  // OTP mode
  const [otpValue, setOtpValue] = useState("");
  const [focused, setFocused] = useState(false);
  const hiddenInputRef = useRef<HTMLInputElement>(null);

  // Recovery mode
  const [recoveryCode, setRecoveryCode] = useState("");

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(false);

  const navigate = useNavigate();
  const setAuth = useAuthStore((state) => state.setAuth);
  const tempToken = useAuthStore((state) => state.tempToken) ?? "";
  useEffect(() => {
    if (mode === "otp") {
      setTimeout(() => hiddenInputRef.current?.focus(), 50);
    }
  }, [mode]);

  // ── Shared verify logic ────────────────────────────────────────
  const doVerify = useCallback(
    async (code: string) => {
      if (!code || loading) return;
      setLoading(true);
      setError(false);
      try {
        // const tempToken = localStorage.getItem("temp-token") ?? "";
        const res = await authApi.verifyLoginOtp({ otpCode: code, tempToken });
        const { token } = res.data.result;

        setAuth(token, "", null);

        const { data } = await userApi.getMe();
        setAuth(token, "", data.result);

        toast.success("Authentication successful!");
        navigate("/dashboard", { replace: true });
      } catch {
        setError(true);
        if (mode === "otp") {
          setOtpValue("");
          setTimeout(() => {
            setError(false);
            hiddenInputRef.current?.focus();
          }, 600);
        } else {
          setTimeout(() => setError(false), 600);
        }
        toast.error(
          mode === "otp"
            ? "The OTP is incorrect or has expired."
            : "The recovery code is invalid or has already been used.",
        );
      } finally {
        setLoading(false);
      }
    },
    [loading, mode, navigate, setAuth],
  );

  // ── OTP handlers ───────────────────────────────────────────────
  const handleHiddenChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const val = e.target.value.replace(/\D/g, "").slice(0, 6);
    setOtpValue(val);
    if (val.length === 6) doVerify(val);
  };

  const handlePaste = (e: React.ClipboardEvent<HTMLInputElement>) => {
    e.preventDefault();
    const pasted = e.clipboardData
      .getData("text")
      .replace(/\D/g, "")
      .slice(0, 6);
    setOtpValue(pasted);
    if (pasted.length === 6) doVerify(pasted);
  };

  // ── Switch mode ────────────────────────────────────────────────
  const switchMode = (next: "otp" | "recovery") => {
    setMode(next);
    setError(false);
    setOtpValue("");
    setRecoveryCode("");
  };

  const isOtpComplete = otpValue.length === 6;

  return (
    <div className="flex min-h-screen flex-col bg-background text-foreground">
      <header className="flex h-15 items-center border-b border-border px-6">
        <Logo />
      </header>

      <main className="flex flex-1 items-center justify-center px-6 py-12">
        <div className="flex w-full max-w-[420px] flex-col items-center gap-6 text-center">
          <span
            className={`flex size-14 items-center justify-center rounded-2xl transition-colors ${
              error ? "bg-danger-soft text-danger" : "bg-brand-soft text-brand"
            }`}
          >
            {mode === "recovery" ? <Key size={24} /> : <ShieldCheck size={26} />}
          </span>
          <div className="flex flex-col gap-2">
            <h1 className="text-[26px] font-bold tracking-tight">
              {mode === "otp" ? "Enter your 6-digit code" : "Use a recovery code"}
            </h1>
            <p className="text-[15px] leading-relaxed text-muted-foreground">
              {mode === "otp"
                ? "Open your authenticator app. The code changes every 30 seconds."
                : "Enter one of the codes you saved when you turned on 2FA. Each works once."}
            </p>
          </div>

          {mode === "otp" ? (
            <>
              <div
                onClick={() => hiddenInputRef.current?.focus()}
                className="relative flex cursor-text justify-center gap-2"
              >
                <input
                  ref={hiddenInputRef}
                  value={otpValue}
                  onChange={handleHiddenChange}
                  onPaste={handlePaste}
                  onKeyDown={(e) => e.key === "Enter" && doVerify(otpValue)}
                  onFocus={() => setFocused(true)}
                  onBlur={() => setFocused(false)}
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  aria-label="6-digit code"
                  className="pointer-events-none absolute h-px w-px opacity-0"
                />
                {Array.from({ length: 6 }).map((_, i) => {
                  const isCursor = focused && i === otpValue.length && !isOtpComplete;
                  const hasValue = !!otpValue[i];
                  return (
                    <div
                      key={i}
                      aria-hidden="true"
                      className={`flex h-[60px] w-[52px] select-none items-center justify-center rounded-[10px] border bg-background font-mono text-2xl font-medium transition-colors ${
                        i === 3 ? "ml-2" : ""
                      } ${
                        error
                          ? "border-danger text-danger"
                          : isCursor
                            ? "border-2 border-brand"
                            : hasValue
                              ? "border-foreground/40"
                              : "border-subtle-foreground/50"
                      }`}
                    >
                      {hasValue ? (
                        otpValue[i]
                      ) : isCursor ? (
                        <span className="block h-7 w-0.5 animate-pulse bg-foreground" />
                      ) : null}
                    </div>
                  );
                })}
              </div>

              {error && (
                <p role="alert" className="-mt-2 text-sm text-danger">
                  That code didn't work. Try the current one.
                </p>
              )}

              <button
                type="button"
                onClick={() => doVerify(otpValue)}
                disabled={!isOtpComplete || loading}
                className="btn btn-primary btn-lg w-full"
              >
                {loading && <Loader2 size={16} className="animate-spin" />}
                {loading ? "Verifying…" : "Verify and sign in"}
              </button>
              <button type="button" onClick={() => switchMode("recovery")} className="text-sm text-brand hover:underline">
                Use a recovery code instead
              </button>
            </>
          ) : (
            <>
              <input
                type="text"
                aria-label="Recovery code"
                placeholder="XXXX-XXXX-XXXX"
                value={recoveryCode}
                onChange={(e) => setRecoveryCode(e.target.value.toUpperCase())}
                onKeyDown={(e) => e.key === "Enter" && doVerify(recoveryCode)}
                autoFocus
                aria-invalid={error || undefined}
                className="input h-14 text-center font-mono text-lg tracking-widest"
              />
              {error && (
                <p role="alert" className="-mt-2 text-sm text-danger">
                  Invalid or already used recovery code.
                </p>
              )}
              <button
                type="button"
                onClick={() => doVerify(recoveryCode)}
                disabled={!recoveryCode.trim() || loading}
                className="btn btn-primary btn-lg w-full"
              >
                {loading && <Loader2 size={16} className="animate-spin" />}
                {loading ? "Verifying…" : "Sign in with recovery code"}
              </button>
              <button type="button" onClick={() => switchMode("otp")} className="text-sm text-brand hover:underline">
                Use the authenticator app instead
              </button>
            </>
          )}

          <p className="text-sm text-muted-foreground">
            This step expires 5 minutes after you signed in.{" "}
            <button type="button" onClick={() => navigate("/login")} className="text-brand hover:underline">
              Back to sign in
            </button>
          </p>
        </div>
      </main>
    </div>
  );
};

export default TwoFactorPage;
