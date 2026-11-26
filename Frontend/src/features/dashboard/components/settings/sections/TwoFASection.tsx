import { useState, useEffect } from "react";
import { ShieldCheck, ShieldOff, ChevronRight, Loader2, AlertTriangle, Copy, CheckCircle } from "lucide-react";
import { toast } from "sonner";
import { authApi } from "@/features/auth/api/authApi";
import { extractApiError } from "@/shared/api/apiError";
import OtpInput from "@/features/dashboard/components/settings/controls/OtpInput";
import Switch from "@/features/dashboard/components/settings/controls/Switch";

type TwoFAStep = "idle" | "setup" | "confirm" | "disable_confirm";
type DisableMode = "otp" | "recovery";

interface SetupData {
  qrCodeBase64: string;
  totpSecret: string;
}

function SecretCopyRow({ secret }: { secret: string }) {
  const [copied, setCopied] = useState(false);
  const handleCopy = () => {
    navigator.clipboard.writeText(secret);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };
  return (
    <div className="mt-2 flex items-center gap-2 rounded-lg bg-surface px-3 py-2.5">
      <code className="flex-1 break-all font-mono text-[13px] tracking-wider">{secret}</code>
      <button
        type="button"
        onClick={handleCopy}
        aria-label={copied ? "Secret copied" : "Copy secret"}
        className={`flex size-8 shrink-0 items-center justify-center rounded-full hover:bg-surface-strong ${
          copied ? "text-brand" : "text-muted-foreground"
        }`}
      >
        {copied ? <CheckCircle size={15} /> : <Copy size={15} />}
      </button>
    </div>
  );
}

function StepBar({ current }: { current: number }) {
  const labels = ["Scan QR code", "Verify code"];
  return (
    <ol className="mb-5 flex gap-2">
      {labels.map((label, i) => (
        <li key={label} className="flex flex-1 flex-col gap-1.5">
          <span className={`h-1 rounded-full ${i <= current ? "bg-brand" : "bg-surface-strong"}`} />
          <span className={`text-xs ${i <= current ? "font-medium text-foreground" : "text-muted-foreground"}`}>
            {i + 1}. {label}
          </span>
        </li>
      ))}
    </ol>
  );
}

export default function TwoFASection() {
  const [enabled, setEnabled] = useState(false);
  const [initialLoading, setInitialLoading] = useState(true);
  const [step, setStep] = useState<TwoFAStep>("idle");
  const [setupData, setSetupData] = useState<SetupData | null>(null);
  const [otpCode, setOtpCode] = useState("");
  const [loading, setLoading] = useState(false);
  const [recoveryCodes, setRecoveryCodes] = useState<string[]>([]);
  const [showRecovery, setShowRecovery] = useState(false);
  const [disableMode, setDisableMode] = useState<DisableMode>("otp");

  useEffect(() => {
    authApi
      .get2FAStatus()
      .then(({ data }) => setEnabled(data.result))
      .catch(() => {})
      .finally(() => setInitialLoading(false));
  }, []);

  const handleToggle = () => {
    if (loading || initialLoading) return;
    if (!enabled) {
      startSetup();
    } else {
      setStep("disable_confirm");
      setOtpCode("");
    }
  };

  const startSetup = async () => {
    setLoading(true);
    try {
      const { data } = await authApi.enable2FA();
      setSetupData({ qrCodeBase64: data.result.qrCodeBase64, totpSecret: data.result.totpSecret });
      setStep("setup");
      setOtpCode("");
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setLoading(false);
    }
  };

  const handleConfirmEnable = async () => {
    if (otpCode.length !== 6) return;
    setLoading(true);
    try {
      const { data } = await authApi.confirm2FA({ otpCode });
      setRecoveryCodes(data.result.recoveryCodes);
      setShowRecovery(true);
      setEnabled(true);
      setStep("idle");
      setSetupData(null);
      setOtpCode("");
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setLoading(false);
    }
  };

  const handleConfirmDisable = async () => {
    setLoading(true);
    try {
      if (disableMode === "otp") {
        if (otpCode.length !== 6) {
          toast.error("Please enter a 6-digit code.");
          return;
        }
        await authApi.disable2FA({ otpCode });
      } else {
        if (!otpCode.trim()) {
          toast.error("Please enter your recovery code.");
          return;
        }
        await authApi.disableWithRecovery({ recoveryCode: otpCode });
      }
      setEnabled(false);
      setStep("idle");
      setOtpCode("");
      setDisableMode("otp");
      toast.success("Two-factor authentication turned off.");
    } catch (e) {
      toast.error(extractApiError(e) ?? "Invalid code. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  const handleCancel = () => {
    setStep("idle");
    setSetupData(null);
    setOtpCode("");
  };

  return (
    <div className="flex max-w-[560px] flex-col gap-4">
      {/* Status */}
      <div className="panel flex flex-wrap items-center gap-4 p-4">
        <span
          className={`flex size-10 shrink-0 items-center justify-center rounded-[10px] ${
            enabled ? "bg-brand-soft text-brand" : "bg-surface text-muted-foreground"
          }`}
        >
          {initialLoading ? (
            <Loader2 size={18} className="animate-spin" />
          ) : enabled ? (
            <ShieldCheck size={20} />
          ) : (
            <ShieldOff size={20} />
          )}
        </span>
        <div className="flex min-w-[180px] flex-1 flex-col gap-0.5">
          <span className="text-sm font-semibold">
            {initialLoading ? "Checking…" : enabled ? "On" : "Off"}
          </span>
          <span className="text-[13px] text-muted-foreground">
            {enabled
              ? "You enter a code from your authenticator app at every sign-in."
              : "Ask for a code from your authenticator app at every sign-in."}
          </span>
        </div>
        <Switch enabled={enabled} onChange={handleToggle} label="Two-factor authentication" />
      </div>

      {/* Setup: scan */}
      {step === "setup" && setupData && (
        <div className="panel p-5">
          <StepBar current={0} />
          <p className="mb-1 text-sm font-semibold">Scan with your authenticator app</p>
          <p className="mb-4 text-[13px] leading-relaxed text-muted-foreground">
            In Google Authenticator, Authy or 1Password, add an account and scan this code.
          </p>
          <div className="flex flex-wrap items-start gap-5">
            <img
              src={`data:image/png;base64,${setupData.qrCodeBase64}`}
              alt="QR code for your authenticator app"
              width={160}
              height={160}
              className="mx-auto size-40 rounded-lg border border-border bg-white p-2 sm:mx-0"
            />
            <div className="min-w-[180px] flex-1">
              <p className="text-[13px] font-medium">Can't scan? Enter this key</p>
              <SecretCopyRow secret={setupData.totpSecret} />
            </div>
          </div>
          <div className="mt-5 flex gap-2">
            <button type="button" className="btn btn-ghost" onClick={handleCancel}>
              Cancel
            </button>
            <button
              type="button"
              className="btn btn-primary flex-1"
              onClick={() => {
                setStep("confirm");
                setOtpCode("");
              }}
            >
              Next <ChevronRight size={15} />
            </button>
          </div>
        </div>
      )}

      {/* Setup: confirm */}
      {step === "confirm" && (
        <div className="panel p-5">
          <StepBar current={1} />
          <p className="mb-1 text-sm font-semibold">Enter the code from the app</p>
          <p className="mb-4 text-[13px] text-muted-foreground">Type the 6-digit code shown for Codequill.</p>
          <OtpInput value={otpCode} onChange={setOtpCode} />
          <div className="mt-4 flex gap-2">
            <button type="button" className="btn btn-ghost" onClick={() => setStep("setup")}>
              Back
            </button>
            <button
              type="button"
              className="btn btn-brand flex-1"
              onClick={handleConfirmEnable}
              disabled={loading || otpCode.length !== 6}
            >
              {loading && <Loader2 size={15} className="animate-spin" />}
              Turn on
            </button>
          </div>
        </div>
      )}

      {/* Disable */}
      {step === "disable_confirm" && (
        <div className="rounded-xl border border-danger/40 bg-danger-soft/50 p-5">
          <p className="mb-3 flex items-center gap-2 text-sm font-semibold text-danger">
            <AlertTriangle size={16} /> Turn off two-factor authentication
          </p>
          <div className="mb-4 flex gap-1 rounded-full bg-background p-1" role="tablist" aria-label="Confirm with">
            {(["otp", "recovery"] as DisableMode[]).map((m) => (
              <button
                key={m}
                type="button"
                role="tab"
                aria-selected={disableMode === m}
                onClick={() => {
                  setDisableMode(m);
                  setOtpCode("");
                }}
                className={`h-9 flex-1 rounded-full text-[13px] transition-colors ${
                  disableMode === m ? "bg-foreground font-medium text-background" : "text-muted-foreground"
                }`}
              >
                {m === "otp" ? "Authenticator code" : "Recovery code"}
              </button>
            ))}
          </div>
          <p className="mb-3 text-[13px] text-muted-foreground">
            {disableMode === "otp"
              ? "Enter the 6-digit code from your authenticator app."
              : "Enter one of your saved recovery codes. It can only be used once."}
          </p>
          {disableMode === "otp" ? (
            <OtpInput value={otpCode} onChange={setOtpCode} />
          ) : (
            <input
              type="text"
              aria-label="Recovery code"
              placeholder="XXXX-XXXX-XXXX"
              value={otpCode}
              onChange={(e) => setOtpCode(e.target.value.toUpperCase())}
              autoFocus
              className="input h-12 text-center font-mono tracking-widest"
            />
          )}
          <div className="mt-4 flex gap-2">
            <button type="button" className="btn btn-ghost" onClick={handleCancel}>
              Cancel
            </button>
            <button
              type="button"
              onClick={handleConfirmDisable}
              disabled={loading || (disableMode === "otp" ? otpCode.length !== 6 : !otpCode.trim())}
              className="btn flex-1 bg-danger text-white hover:opacity-90"
            >
              {loading && <Loader2 size={15} className="animate-spin" />}
              Turn off
            </button>
          </div>
        </div>
      )}

      {/* Recovery codes */}
      {showRecovery && (
        <div className="panel p-5">
          <p className="mb-1 text-sm font-semibold">Save your recovery codes</p>
          <p className="mb-4 text-[13px] leading-relaxed text-muted-foreground">
            Each code works once. Use one to sign in or turn off 2FA if you lose your phone.
          </p>
          <div className="mb-4 grid grid-cols-2 gap-2">
            {recoveryCodes.map((code) => (
              <code key={code} className="rounded-lg bg-surface px-3 py-2 text-center font-mono text-[13px] tracking-wide">
                {code}
              </code>
            ))}
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              className="btn btn-outline flex-1"
              onClick={() => {
                navigator.clipboard.writeText(recoveryCodes.join("\n"));
                toast.success("Copied to clipboard");
              }}
            >
              <Copy size={15} /> Copy all
            </button>
            <button type="button" className="btn btn-primary flex-1" onClick={() => setShowRecovery(false)}>
              I've saved them
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
