import { useState } from "react";
import { Link } from "react-router-dom";
import { Check, Eye, EyeOff, Loader2, MailCheck } from "lucide-react";
import { toast } from "sonner";
import { authApi } from "@/features/auth/api/authApi";
import { extractApiError } from "@/shared/api/apiError";
import { AuthShell, Divider, OAuthButtons } from "@/features/auth/components/AuthShell";
import { ResendVerificationButton } from "@/features/auth/components/ResendVerificationButton";
import { useSeo } from "@/shared/lib/seo";

type Field = "name" | "email" | "password" | "confirm";

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function validate(form: Record<Field, string>): Partial<Record<Field, string>> {
  const errors: Partial<Record<Field, string>> = {};
  if (!form.name.trim()) errors.name = "Enter your name.";
  if (!form.email.trim()) errors.email = "Enter your email.";
  else if (!EMAIL_RE.test(form.email)) errors.email = "Enter a valid email address.";
  if (form.password.length < 8) errors.password = "Use at least 8 characters.";
  if (form.confirm !== form.password) errors.confirm = "Passwords do not match.";
  return errors;
}

const FEATURES = [
  { title: "Write with an AI assistant", body: "Rewrite, shorten or fix grammar on any selection." },
  { title: "Review before you publish", body: "Readability, SEO and engagement scores with one tip each." },
  { title: "Talk with writers you follow", body: "Chat unlocks when you follow each other." },
];

function RegisterPage() {
  useSeo({ title: "Create your account", noindex: true });
  const [showPassword, setShowPassword] = useState(false);
  const [form, setForm] = useState<Record<Field, string>>({ name: "", email: "", password: "", confirm: "" });
  const [touched, setTouched] = useState<Partial<Record<Field, boolean>>>({});
  const [submitted, setSubmitted] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  // set once the account exists: the email must be confirmed before signing in (S-3)
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null);

  const errors = validate(form);
  const showError = (k: Field) => (submitted || touched[k]) && errors[k];
  const update = (k: Field, v: string) => setForm((f) => ({ ...f, [k]: v }));
  const blur = (k: Field) => setTouched((t) => ({ ...t, [k]: true }));

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitted(true);
    if (Object.keys(errors).length > 0) return;
    setSubmitting(true);
    try {
      await authApi.register({ fullName: form.name, email: form.email, passwordHash: form.password });
      setRegisteredEmail(form.email.trim());
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const fieldProps = (k: Field) => ({
    value: form[k],
    onChange: (e: React.ChangeEvent<HTMLInputElement>) => update(k, e.target.value),
    onBlur: () => blur(k),
    "aria-invalid": showError(k) ? true : undefined,
    "aria-describedby": showError(k) ? `register-${k}-error` : undefined,
  });

  const errorText = (k: Field) =>
    showError(k) ? (
      <span id={`register-${k}-error`} className="field-error">
        {errors[k]}
      </span>
    ) : null;

  const aside = (
        <ol className="flex flex-col gap-6">
      {FEATURES.map((f, i) => (
        <li key={f.title} className="flex gap-3.5">
          <span className="flex size-7 shrink-0 items-center justify-center rounded-full bg-foreground text-[13px] font-semibold text-background">
            {i + 1}
          </span>
          <span className="flex flex-col gap-1">
            <span className="text-base font-semibold">{f.title}</span>
            <span className="text-sm leading-relaxed text-muted-foreground">{f.body}</span>
          </span>
        </li>
      ))}
    </ol>
  );

  if (registeredEmail) {
    return (
      <AuthShell aside={aside}>
        <div className="flex w-full max-w-[400px] flex-col items-start gap-4" role="status">
          <MailCheck size={32} className="text-brand" />
          <h1 className="text-[28px] font-bold tracking-tight">Check your inbox</h1>
          <p className="text-[15px] leading-relaxed text-muted-foreground">
            We sent a confirmation link to <span className="font-medium text-foreground">{registeredEmail}</span>.
            Open it to finish creating your account; it expires in 24 hours.
          </p>
          <div className="mt-2 flex flex-wrap gap-2">
            <ResendVerificationButton email={registeredEmail} />
            <Link to="/login" className="btn btn-ghost">
              Back to sign in
            </Link>
          </div>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      aside={aside}
    >
      <form onSubmit={handleSubmit} className="flex w-full max-w-[400px] flex-col gap-[18px]" noValidate>
        <div className="mb-2 flex flex-col gap-1.5">
          <h1 className="text-[28px] font-bold tracking-tight">Create your account</h1>
          <p className="text-[15px] text-muted-foreground">Free, and it takes a minute.</p>
        </div>

        <OAuthButtons compact />
        <Divider label="or with email" />

        <label className="field">
          Full name
          <input className="input h-[46px]" autoComplete="name" {...fieldProps("name")} />
          {errorText("name")}
        </label>
        <label className="field">
          Email
          <input type="email" className="input h-[46px]" autoComplete="email" placeholder="you@company.dev" {...fieldProps("email")} />
          {errorText("email")}
        </label>
        <label className="field">
          Password
          <span className="relative">
            <input
              type={showPassword ? "text" : "password"}
              className="input h-[46px] pr-11"
              autoComplete="new-password"
              {...fieldProps("password")}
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
          {form.password.length > 0 && !showError("password") && (
            <span
              className={`flex items-center gap-1.5 text-xs font-normal ${
                form.password.length >= 8 ? "text-brand" : "text-muted-foreground"
              }`}
            >
              <Check size={14} strokeWidth={2.4} aria-hidden="true" /> 8+ characters
            </span>
          )}
          {errorText("password")}
        </label>
        <label className="field">
          Confirm password
          <input
            type={showPassword ? "text" : "password"}
            className="input h-[46px]"
            autoComplete="new-password"
            {...fieldProps("confirm")}
          />
          {errorText("confirm")}
        </label>

        <button type="submit" className="btn btn-primary btn-lg mt-1" disabled={submitting}>
          {submitting && <Loader2 size={16} className="animate-spin" />}
          Create account
        </button>
        <p className="text-center text-sm text-muted-foreground">
          Already have an account?{" "}
          <Link to="/login" className="font-medium text-brand hover:underline">
            Sign in
          </Link>
        </p>
      </form>
    </AuthShell>
  );
}

export default RegisterPage;
