import { useState } from "react";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { authApi } from "@/features/auth/api/authApi";
import { extractApiError } from "@/shared/api/apiError";

/** "Send the link again" for an unconfirmed email (audit 28/11 S-3). The server is rate limited. */
export function ResendVerificationButton({
  email,
  className = "btn btn-outline",
}: {
  email: string;
  className?: string;
}) {
  const [sending, setSending] = useState(false);

  const resend = async () => {
    setSending(true);
    try {
      await authApi.resendVerification(email);
      toast.success("If this address needs confirming, a new link is on its way.");
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setSending(false);
    }
  };

  return (
    <button type="button" className={className} onClick={resend} disabled={sending || !email}>
      {sending && <Loader2 size={15} className="animate-spin" />}
      Send the link again
    </button>
  );
}
