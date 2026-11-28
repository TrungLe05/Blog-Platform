import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "sonner";
import { Bot, Flag, Loader2, MessageSquareWarning, X } from "lucide-react";
import RichContent from "@/shared/components/common/RichContent";
import { Select } from "@/shared/components/ui/select";
import { extractApiError } from "@/shared/api/apiError";
import { adminApi } from "@/features/admin/api/adminApi";
import { BlogReview, ModerationReport, ReportSource } from "@/features/admin/types/admin.types";
import { StatusBadge } from "@/features/admin/components/StatusBadge";
import { AccountAction, AccountActionDialog } from "@/features/admin/components/AccountActionDialog";

const SOURCE_OPTIONS = [
  { value: "ALL", label: "All sources" },
  { value: "AI", label: "AI" },
  { value: "USER_REPORT", label: "Reader reports" },
  { value: "APPEAL", label: "Appeals" },
] as const;

const SOURCE_LABEL: Record<ReportSource, string> = { AI: "AI", USER_REPORT: "Reader report", APPEAL: "Appeal" };

function SourceIcon({ source }: { source: ReportSource }) {
  const Icon = source === "AI" ? Bot : source === "APPEAL" ? MessageSquareWarning : Flag;
  return <Icon size={15} className="shrink-0 text-muted-foreground" aria-hidden="true" />;
}

function ReportLine({ r }: { r: ModerationReport }) {
  return (
    <div className="flex flex-col gap-1 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <SourceIcon source={r.source} />
        <span className="font-medium">{SOURCE_LABEL[r.source]}</span>
        {r.verdict && <StatusBadge value={r.verdict === "BLOCK" ? "HIDDEN" : r.verdict === "REVIEW" ? "FLAGGED" : "CLEARED"} />}
        {r.categories.length > 0 && <span className="text-xs text-muted-foreground">{r.categories.join(", ")}</span>}
        {r.confidence != null && (
          <span className="text-xs text-muted-foreground">{Math.round(r.confidence * 100)}% sure</span>
        )}
        <span className="ml-auto text-xs text-muted-foreground">{new Date(r.createdAt).toLocaleString()}</span>
      </div>
      {r.reason && <p className="text-muted-foreground">{r.reason}</p>}
      {r.evidence && (
        <blockquote className="border-l-2 border-border pl-3 text-[13px] italic text-muted-foreground">{r.evidence}</blockquote>
      )}
      {r.status === "RESOLVED" && r.resolution && (
        <p className="text-xs text-muted-foreground">
          Resolved: {r.resolution.toLowerCase()}
          {r.resolutionNote ? ` · ${r.resolutionNote}` : ""}
        </p>
      )}
    </div>
  );
}

/** A story under review: its text, every report, and the decision (docs/admin-roadmap.md §3.4). */
function ReviewPanel({ blogId, onClose, onDecided }: { blogId: string; onClose: () => void; onDecided: () => void }) {
  const [review, setReview] = useState<BlogReview | null>(null);
  const [note, setNote] = useState("");
  const [saving, setSaving] = useState<"CLEAR" | "HIDE" | null>(null);
  const [account, setAccount] = useState<AccountAction | null>(null);

  useEffect(() => {
    let cancelled = false;
    adminApi
      .review(blogId)
      .then((res) => !cancelled && setReview(res.data.result))
      .catch((e) => toast.error(extractApiError(e)));
    return () => {
      cancelled = true;
    };
  }, [blogId]);

  const decide = async (action: "CLEAR" | "HIDE") => {
    setSaving(action);
    try {
      const res = await adminApi.decide(blogId, action, note.trim());
      setReview(res.data.result);
      setNote("");
      toast.success(action === "HIDE" ? "Story hidden" : "Story cleared");
      onDecided();
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setSaving(null);
    }
  };

  return (
    <aside className="panel flex max-h-[calc(100vh-12rem)] flex-col overflow-hidden lg:sticky lg:top-6">
      <div className="flex items-start justify-between gap-3 border-b border-border p-5">
        {review ? (
          <div className="flex min-w-0 flex-col gap-1">
            <div className="flex items-center gap-2">
              <StatusBadge value={review.moderationState} />
              {review.status === "DRAFT" && <StatusBadge value="Draft" />}
            </div>
            <h2 className="font-serif text-xl font-bold leading-snug">{review.title}</h2>
            <p className="text-[13px] text-muted-foreground">
              by{" "}
              <Link to={`/user/${review.authorId}`} className="hover:underline">
                {review.authorName}
              </Link>{" "}
              · {review.authorEmail} · <StatusBadge value={review.authorStatus} />
            </p>
          </div>
        ) : (
          <Loader2 size={20} className="animate-spin text-muted-foreground" />
        )}
        <button type="button" className="icon-btn" onClick={onClose} aria-label="Close review">
          <X size={18} />
        </button>
      </div>

      {review && (
        <div className="flex flex-1 flex-col gap-6 overflow-y-auto p-5">
          <section className="flex flex-col gap-4">
            <h3 className="eyebrow">Reports ({review.reports.length})</h3>
            {review.reports.map((r) => (
              <ReportLine key={r.id} r={r} />
            ))}
          </section>

          <section className="flex flex-col gap-3 border-t border-border pt-5">
            <h3 className="eyebrow">Decision</h3>
            <textarea
              className="input min-h-20"
              value={note}
              maxLength={500}
              onChange={(e) => setNote(e.target.value)}
              placeholder="Note for the author and the audit log (optional)"
            />
            <div className="flex flex-wrap gap-2">
              <button type="button" className="btn btn-primary" disabled={!!saving} onClick={() => decide("CLEAR")}>
                {saving === "CLEAR" && <Loader2 size={15} className="animate-spin" />}
                {review.moderationState === "HIDDEN" ? "Restore story" : "Keep it up"}
              </button>
              {review.moderationState !== "HIDDEN" && (
                <button type="button" className="btn btn-danger" disabled={!!saving} onClick={() => decide("HIDE")}>
                  {saving === "HIDE" && <Loader2 size={15} className="animate-spin" />}
                  Hide story
                </button>
              )}
              <span className="mx-1 self-center text-xs text-muted-foreground">Author:</span>
              <button type="button" className="btn btn-outline btn-sm self-center" onClick={() => setAccount("warn")}>
                Warn
              </button>
              <button type="button" className="btn btn-outline btn-sm self-center" onClick={() => setAccount("suspend")}>
                Suspend
              </button>
            </div>
            <p className="text-xs text-muted-foreground">
              The AI only hides or flags stories. Warnings and suspensions are always an admin's call.
            </p>
          </section>

          <section className="flex flex-col gap-3 border-t border-border pt-5">
            <h3 className="eyebrow">Story</h3>
            {review.summary && <p className="text-sm text-muted-foreground">{review.summary}</p>}
            <RichContent html={review.content} />
          </section>
        </div>
      )}

      <AccountActionDialog
        target={account && review ? { id: review.authorId, fullName: review.authorName } : null}
        action={account ?? "warn"}
        onClose={() => setAccount(null)}
        onDone={(u) => setReview((r) => (r ? { ...r, authorStatus: u.status } : r))}
      />
    </aside>
  );
}

/** The moderation queue (docs/admin-roadmap.md §4.1). */
export function ModerationView() {
  const [status, setStatus] = useState<"OPEN" | "RESOLVED">("OPEN");
  const [source, setSource] = useState<(typeof SOURCE_OPTIONS)[number]["value"]>("ALL");
  const [reports, setReports] = useState<ModerationReport[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  // bumped after a decision so the queue reloads
  const [reload, setReload] = useState(0);
  const [loadedKey, setLoadedKey] = useState<string | null>(null);
  const requestKey = JSON.stringify([status, source, reload]);
  const loading = loadedKey !== requestKey;

  useEffect(() => {
    let cancelled = false;
    adminApi
      .reports({ status, source: source === "ALL" ? undefined : (source as ReportSource), size: 50 })
      .then((res) => !cancelled && setReports(res.data.result.items))
      .catch((e) => !cancelled && toast.error(extractApiError(e)))
      .finally(() => !cancelled && setLoadedKey(requestKey));
    return () => {
      cancelled = true;
    };
  }, [status, source, requestKey]);

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="tabs" role="tablist" aria-label="Report status">
          {(["OPEN", "RESOLVED"] as const).map((s) => (
            <button key={s} type="button" role="tab" aria-selected={status === s} className="tab" onClick={() => setStatus(s)}>
              {s === "OPEN" ? "Open" : "Resolved"}
            </button>
          ))}
        </div>
        <div className="w-48">
          <Select aria-label="Source" value={source} options={SOURCE_OPTIONS} onValueChange={setSource} />
        </div>
      </div>

      <div className={`grid gap-5 ${selected ? "lg:grid-cols-[minmax(0,1fr)_minmax(0,1.2fr)]" : ""}`}>
        <div className="panel flex flex-col">
          {loading && <p className="p-6 text-sm text-muted-foreground">Loading…</p>}
          {!loading && reports.length === 0 && (
            <p className="p-8 text-center text-sm text-muted-foreground">
              {status === "OPEN" ? "Nothing waiting for review." : "No resolved reports yet."}
            </p>
          )}
          {reports.map((r) => (
            <button
              key={r.id}
              type="button"
              onClick={() => setSelected(r.blogId)}
              aria-current={selected === r.blogId ? "true" : undefined}
              className={`flex flex-col gap-1.5 border-b border-border px-5 py-4 text-left transition-colors last:border-0 ${
                selected === r.blogId ? "bg-surface" : "hover:bg-surface/60"
              }`}
            >
              <span className="flex items-center gap-2">
                <SourceIcon source={r.source} />
                <span className="min-w-0 flex-1 truncate font-medium">{r.blogTitle}</span>
                <StatusBadge value={r.blogModerationState} />
              </span>
              <span className="truncate text-[13px] text-muted-foreground">
                {SOURCE_LABEL[r.source]}
                {r.categories.length > 0 && ` · ${r.categories.join(", ")}`}
                {r.reason && ` · ${r.reason}`}
              </span>
              <span className="text-xs text-muted-foreground">
                {r.authorName} · {new Date(r.createdAt).toLocaleString()}
              </span>
            </button>
          ))}
        </div>

        {selected && (
          <ReviewPanel key={selected} blogId={selected} onClose={() => setSelected(null)} onDecided={() => setReload((n) => n + 1)} />
        )}
      </div>
    </div>
  );
}
