import { useEffect, useState } from "react";
import { Sparkles, Check, X, ArrowDown, Loader2 } from "lucide-react";

interface Props {
  originalText: string;
  resultText: string | null;
  isLoading: boolean;
  onAccept: () => void;
  onDiscard: () => void;
}

/** AI rewrite suggestion: bottom sheet on mobile, floating card on desktop (see .ai-result-panel). */
export function AIResultPanel({ originalText, resultText, isLoading, onAccept, onDiscard }: Props) {
  const [visible, setVisible] = useState(false);

  // Slide-in animation
  useEffect(() => {
    const show = Boolean(isLoading || resultText);
    const id = requestAnimationFrame(() => setVisible(show));
    return () => cancelAnimationFrame(id);
  }, [isLoading, resultText]);

  if (!isLoading && !resultText) return null;

  return (
    <div
      className="ai-result-panel z-[9998] flex flex-col overflow-hidden border border-border bg-popover transition-transform duration-300 ease-out"
      data-ai-result-panel
      data-visible={visible}
      role="dialog"
      aria-label="AI suggestion"
    >
      <div className="flex shrink-0 items-center justify-between border-b border-border px-4 py-3">
        <span className="eyebrow flex items-center gap-2 text-brand">
          <Sparkles size={14} />
          AI suggestion
          {isLoading && <Loader2 size={13} className="animate-spin text-muted-foreground" />}
        </span>
        <button type="button" onClick={onDiscard} aria-label="Close suggestion" className="icon-btn size-8">
          <X size={15} />
        </button>
      </div>

      <div className="flex flex-1 flex-col gap-3 overflow-y-auto p-4">
        <div className="flex flex-col gap-1.5">
          <p className="eyebrow">Original</p>
          <p className="line-clamp-4 rounded-lg bg-surface px-3 py-2.5 text-sm leading-relaxed text-muted-foreground">
            {originalText}
          </p>
        </div>

        <ArrowDown size={16} className="mx-auto text-subtle-foreground" aria-hidden="true" />

        <div className="flex flex-col gap-1.5">
          <p className="eyebrow text-brand">Suggestion</p>
          {isLoading ? (
            <div className="flex flex-col gap-2 rounded-lg border border-border px-3 py-3" aria-hidden="true">
              <div className="h-3 w-full animate-pulse rounded bg-surface" />
              <div className="h-3 w-11/12 animate-pulse rounded bg-surface" />
              <div className="h-3 w-3/4 animate-pulse rounded bg-surface" />
            </div>
          ) : (
            <p className="rounded-lg border border-brand/40 bg-brand-soft/60 px-3 py-2.5 font-serif text-base leading-relaxed text-reading">
              {resultText}
            </p>
          )}
        </div>
      </div>

      <div className="flex shrink-0 justify-end gap-2 border-t border-border px-4 py-3">
        <button type="button" onClick={onDiscard} className="btn btn-ghost btn-sm">
          <X size={14} /> Discard
        </button>
        <button type="button" onClick={onAccept} disabled={isLoading || !resultText} className="btn btn-primary btn-sm">
          <Check size={14} /> Replace
        </button>
      </div>
    </div>
  );
}
