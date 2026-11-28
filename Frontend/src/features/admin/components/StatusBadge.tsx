import { AccountStatus, ModerationState } from "@/features/admin/types/admin.types";

const STYLES: Record<string, string> = {
  ACTIVE: "bg-surface text-muted-foreground",
  NONE: "bg-surface text-muted-foreground",
  CLEARED: "bg-brand-soft text-brand",
  PENDING: "bg-surface text-muted-foreground",
  WARNED: "bg-warning-soft text-warning",
  FLAGGED: "bg-warning-soft text-warning",
  SUSPENDED: "bg-danger-soft text-danger",
  HIDDEN: "bg-danger-soft text-danger",
};

const LABELS: Record<string, string> = {
  NONE: "Not flagged",
  PENDING: "Checking",
  FLAGGED: "Flagged",
  HIDDEN: "Hidden",
  CLEARED: "Cleared",
  ACTIVE: "Active",
  WARNED: "Warned",
  SUSPENDED: "Suspended",
};

/** Account status or story moderation state as a small pill. */
export function StatusBadge({ value }: { value: AccountStatus | ModerationState | string }) {
  return (
    <span
      className={`inline-flex shrink-0 items-center rounded-full px-2 py-0.5 text-[11px] font-medium ${
        STYLES[value] ?? STYLES.NONE
      }`}
    >
      {LABELS[value] ?? value}
    </span>
  );
}
