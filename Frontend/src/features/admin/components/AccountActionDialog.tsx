import { useState } from "react";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/shared/components/ui/dialog";
import { Select } from "@/shared/components/ui/select";
import { adminApi } from "@/features/admin/api/adminApi";
import { AdminUser } from "@/features/admin/types/admin.types";
import { extractApiError } from "@/shared/api/apiError";

export type AccountAction = "warn" | "suspend" | "reactivate";

const COPY: Record<AccountAction, { title: string; button: string; hint: string }> = {
  warn: {
    title: "Warn",
    button: "Send warning",
    hint: "Nothing is blocked. The person sees this reason in their dashboard.",
  },
  suspend: {
    title: "Suspend",
    button: "Suspend account",
    hint: "Signs them out everywhere at once and blocks sign-in. They see this reason.",
  },
  reactivate: {
    title: "Reactivate",
    button: "Reactivate",
    hint: "Lifts a suspension or warning. The reason is kept in the audit log.",
  },
};

const DURATIONS = [
  { value: "1", label: "1 day" },
  { value: "7", label: "7 days" },
  { value: "30", label: "30 days" },
  { value: "forever", label: "Until lifted" },
] as const;

/** Warn, suspend or reactivate one account; every action needs a reason (admin-roadmap §1.4). */
export function AccountActionDialog({
  target,
  action,
  onClose,
  onDone,
}: {
  target: { id: string; fullName: string } | null;
  action: AccountAction;
  onClose: () => void;
  onDone: (user: AdminUser) => void;
}) {
  const [reason, setReason] = useState("");
  const [duration, setDuration] = useState<(typeof DURATIONS)[number]["value"]>("7");
  const [saving, setSaving] = useState(false);
  const copy = COPY[action];
  const trimmed = reason.trim();

  const submit = async () => {
    if (!target || !trimmed) return;
    setSaving(true);
    try {
      const res =
        action === "warn"
          ? await adminApi.warn(target.id, trimmed)
          : action === "suspend"
            ? await adminApi.suspend(target.id, trimmed, duration === "forever" ? null : Number(duration))
            : await adminApi.reactivate(target.id, trimmed);
      toast.success(`${copy.title}: ${target.fullName}`);
      setReason("");
      onDone(res.data.result);
      onClose();
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={!!target} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-[460px]">
        <DialogHeader>
          <DialogTitle>
            {copy.title} {target?.fullName}
          </DialogTitle>
        </DialogHeader>
        <div className="flex flex-col gap-4">
          <p className="text-sm text-muted-foreground">{copy.hint}</p>
          <label className="field">
            Reason
            <textarea
              className="input min-h-24"
              value={reason}
              maxLength={500}
              onChange={(e) => setReason(e.target.value)}
              placeholder="What happened, in a sentence or two"
            />
          </label>
          {action === "suspend" && (
            <div className="field">
              <span>Duration</span>
              <Select aria-label="Duration" value={duration} options={DURATIONS} onValueChange={setDuration} />
            </div>
          )}
          <div className="flex justify-end gap-2">
            <button type="button" className="btn btn-ghost" onClick={onClose}>
              Cancel
            </button>
            <button
              type="button"
              className={action === "reactivate" ? "btn btn-primary" : "btn btn-danger"}
              disabled={!trimmed || saving}
              onClick={submit}
            >
              {saving && <Loader2 size={15} className="animate-spin" />}
              {copy.button}
            </button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
