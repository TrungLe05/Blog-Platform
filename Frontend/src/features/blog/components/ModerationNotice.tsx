import { useState } from "react";
import { EyeOff, Loader2 } from "lucide-react";
import { toast } from "sonner";
import { apiErrorStatus, extractApiError } from "@/shared/api/apiError";
import { reportApi } from "@/features/blog/api/reportApi";
import { BlogResponse } from "@/features/blog/types/blog.types";

/**
 * Shown to the author only (admin-roadmap §3.4): a hidden story, with a one-time appeal.
 * Readers never see the moderation state.
 */
export function ModerationNotice({ blogId, state }: { blogId: string; state: BlogResponse["moderationState"] }) {
  const [open, setOpen] = useState(false);
  const [note, setNote] = useState("");
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);

  if (state !== "HIDDEN") return null;

  const send = async () => {
    setSending(true);
    try {
      await reportApi.appeal(blogId, note.trim());
      setSent(true);
      toast.success("Appeal sent. An admin will review the story.");
    } catch (e) {
      if (apiErrorStatus(e) === 409) setSent(true);
      toast.error(extractApiError(e));
    } finally {
      setSending(false);
    }
  };

  return (
    <div role="status" className="flex flex-col gap-3 rounded-xl border border-danger/30 bg-danger-soft p-4 text-sm">
      <div className="flex items-start gap-2.5">
        <EyeOff size={18} className="mt-px shrink-0 text-danger" />
        <div className="flex flex-col gap-1">
          <p className="font-semibold text-danger">This story is hidden</p>
          <p className="text-foreground/80">
            Our checks found it may break the content rules, so only you can see it for now. If you think this is a mistake,
            tell an admin why.
          </p>
        </div>
      </div>
      {sent ? (
        <p className="pl-7 text-xs text-muted-foreground">Your appeal is waiting for an admin.</p>
      ) : open ? (
        <div className="flex flex-col gap-2 pl-7">
          <textarea
            className="input min-h-20"
            value={note}
            maxLength={1000}
            onChange={(e) => setNote(e.target.value)}
            placeholder="e.g. It is a tutorial about securing your own server"
          />
          <div className="flex gap-2">
            <button type="button" className="btn btn-primary btn-sm" disabled={!note.trim() || sending} onClick={send}>
              {sending && <Loader2 size={14} className="animate-spin" />}
              Send appeal
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setOpen(false)}>
              Cancel
            </button>
          </div>
        </div>
      ) : (
        <button type="button" className="btn btn-outline btn-sm ml-7 self-start" onClick={() => setOpen(true)}>
          Appeal
        </button>
      )}
    </div>
  );
}
