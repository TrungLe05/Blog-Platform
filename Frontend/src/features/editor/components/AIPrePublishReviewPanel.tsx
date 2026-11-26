import { PrePublishReviewResult } from "@/features/editor/types/editor.types";
import { Sparkles, X, Loader2 } from "lucide-react";

interface CriteriaRow {
  label: string;
  score: number;
  suggestion: string;
}

interface Props {
  open: boolean;
  isLoading: boolean;
  result: PrePublishReviewResult | null;
  onPublishAnyway: () => void;
  onEditMore: () => void;
}

/** Text colour for a 0–100 score: good / ok / weak. Lightness differs as well as hue. */
function scoreTone(score: number) {
  if (score >= 80) return "text-brand";
  if (score >= 60) return "text-[#a15c00] dark:text-[#f0b45e]";
  return "text-danger";
}

/** Side sheet with the AI pre-publish scores (readability, SEO, engagement, summary). */
export function AIPrePublishReviewPanel({ open, isLoading, result, onPublishAnyway, onEditMore }: Props) {
  if (!open) return null;

  const rows: CriteriaRow[] | null = result
    ? [
        { label: "Readability", score: result.readability.score, suggestion: result.readability.suggestion },
        { label: "SEO", score: result.seo.score, suggestion: result.seo.suggestion },
        { label: "Engagement", score: result.engagement.score, suggestion: result.engagement.suggestion },
        { label: "Summary", score: result.summaryQuality.score, suggestion: result.summaryQuality.suggestion },
      ]
    : null;

  const overallScore = rows ? Math.round(rows.reduce((sum, r) => sum + r.score, 0) / rows.length) : null;

  return (
    <div
      className="fixed inset-0 z-[10000] flex justify-end bg-black/30"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onEditMore();
      }}
    >
      <aside
        role="dialog"
        aria-modal="true"
        aria-label="Pre-publish review"
        className="flex h-full w-[420px] max-w-[92vw] flex-col border-l border-border bg-background shadow-[-8px_0_30px_rgb(0_0_0/0.10)] animate-in slide-in-from-right duration-200"
      >
        <div className="flex items-center justify-between border-b border-border px-5 py-4">
          <span className="flex items-center gap-2 text-[15px] font-semibold">
            <Sparkles size={16} className="text-brand" />
            Pre-publish review
          </span>
          <button type="button" onClick={onEditMore} aria-label="Close review" className="icon-btn size-9">
            <X size={18} />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-5">
          {isLoading ? (
            <div className="flex h-full flex-col items-center justify-center gap-3 text-muted-foreground">
              <Loader2 size={26} className="animate-spin text-brand" />
              <p className="text-sm">Reading your draft…</p>
            </div>
          ) : rows ? (
            <div className="flex flex-col gap-6">
              {overallScore !== null && (
                <div className="flex items-end justify-between border-b border-border pb-5">
                  <div className="flex flex-col gap-1">
                    <span className="eyebrow">Overall</span>
                    <span className="text-sm text-muted-foreground">Average of the four checks</span>
                  </div>
                  <span className={`text-5xl font-bold tracking-tight ${scoreTone(overallScore)}`}>{overallScore}</span>
                </div>
              )}

              {rows.map((row) => (
                <div key={row.label} className="flex flex-col gap-2">
                  <div className="flex items-center justify-between text-sm">
                    <span className="font-medium">{row.label}</span>
                    <span className={`font-semibold ${scoreTone(row.score)}`}>{row.score}</span>
                  </div>
                  <div className="h-1.5 rounded-full bg-surface" aria-hidden="true">
                    <div className="h-1.5 rounded-full bg-brand" style={{ width: `${Math.max(0, Math.min(100, row.score))}%` }} />
                  </div>
                  <p className="text-[13px] leading-relaxed text-muted-foreground">{row.suggestion}</p>
                </div>
              ))}
            </div>
          ) : null}
        </div>

        {!isLoading && rows && (
          <div className="flex gap-2 border-t border-border px-5 py-4">
            <button type="button" onClick={onEditMore} className="btn btn-outline flex-1">
              Keep editing
            </button>
            <button type="button" onClick={onPublishAnyway} className="btn btn-brand flex-1">
              Publish
            </button>
          </div>
        )}
      </aside>
    </div>
  );
}
