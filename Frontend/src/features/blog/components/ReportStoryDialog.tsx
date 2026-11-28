import { useState } from "react";
import { Loader2 } from "lucide-react";
import { toast } from "sonner";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/shared/components/ui/dialog";
import { Select } from "@/shared/components/ui/select";
import { extractApiError } from "@/shared/api/apiError";
import { REPORT_CATEGORIES, ReportCategory, reportApi } from "@/features/blog/api/reportApi";

/** "Report this story": a reason and an optional note go to the admin queue (admin-roadmap §3.5). */
export function ReportStoryDialog({ blogId, open, onOpenChange }: { blogId: string; open: boolean; onOpenChange: (o: boolean) => void }) {
  const [category, setCategory] = useState<ReportCategory>("SPAM");
  const [note, setNote] = useState("");
  const [sending, setSending] = useState(false);

  const send = async () => {
    setSending(true);
    try {
      await reportApi.report(blogId, category, note.trim());
      toast.success("Thanks. An admin will look at this story.");
      setNote("");
      onOpenChange(false);
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setSending(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[440px]">
        <DialogHeader>
          <DialogTitle>Report this story</DialogTitle>
        </DialogHeader>
        <div className="flex flex-col gap-4">
          <div className="field">
            <span>What is wrong with it?</span>
            <Select aria-label="Reason" value={category} options={REPORT_CATEGORIES} onValueChange={setCategory} />
          </div>
          <label className="field">
            Details (optional)
            <textarea
              className="input min-h-24"
              value={note}
              maxLength={1000}
              onChange={(e) => setNote(e.target.value)}
              placeholder="Anything that helps an admin find the problem"
            />
          </label>
          <p className="text-xs text-muted-foreground">The author is not told who reported the story.</p>
          <div className="flex justify-end gap-2">
            <button type="button" className="btn btn-ghost" onClick={() => onOpenChange(false)}>
              Cancel
            </button>
            <button type="button" className="btn btn-danger" disabled={sending} onClick={send}>
              {sending && <Loader2 size={15} className="animate-spin" />}
              Send report
            </button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
