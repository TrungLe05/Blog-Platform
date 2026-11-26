import { Loader2 } from "lucide-react";

/** Full-screen blocking loader for actions that must finish before the user continues. */
export default function LoadingSpinner() {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-background/70 backdrop-blur-[2px]"
      role="status"
      aria-live="polite"
    >
      <div className="flex items-center gap-3 rounded-full border border-border bg-background px-5 py-3 shadow-[0_8px_30px_rgb(0_0_0/0.08)]">
        <Loader2 size={18} className="animate-spin text-brand" />
        <span className="text-sm font-medium">Loading…</span>
      </div>
    </div>
  );
}
