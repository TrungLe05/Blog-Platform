import { useEffect, useState } from "react";
import { toast } from "sonner";
import { History, Loader2, Play, RotateCcw } from "lucide-react";
import { Select } from "@/shared/components/ui/select";
import { apiErrorStatus, extractApiError } from "@/shared/api/apiError";
import { adminApi } from "@/features/admin/api/adminApi";
import { AiPrompt, AiPromptHistoryEntry } from "@/features/admin/types/admin.types";

const MAX = 4000;
const FIELD_TYPES = [
  { value: "content", label: "Story text" },
  { value: "summary", label: "Summary" },
  { value: "title", label: "Title" },
] as const;

const usesTitleAndSummary = (key: string) => key === "review.prepublish" || key === "moderation";

/** One prompt: guidance editor, fixed contract, "Try it", history (docs/admin-roadmap.md §2.5). */
function PromptEditor({ prompt, onSaved }: { prompt: AiPrompt; onSaved: (p: AiPrompt) => void }) {
  const [content, setContent] = useState(prompt.content);
  const [saving, setSaving] = useState(false);
  const [history, setHistory] = useState<AiPromptHistoryEntry[] | null>(null);
  const [sample, setSample] = useState("");
  const [sampleTitle, setSampleTitle] = useState("");
  const [sampleSummary, setSampleSummary] = useState("");
  const [fieldType, setFieldType] = useState<(typeof FIELD_TYPES)[number]["value"]>("content");
  const [preview, setPreview] = useState<string | null>(null);
  const [previewing, setPreviewing] = useState(false);

  const dirty = content.trim() !== prompt.content;
  const tooLong = content.length > MAX;

  const save = async () => {
    setSaving(true);
    try {
      const res = await adminApi.savePrompt(prompt.key, content, prompt.version);
      onSaved(res.data.result);
      setHistory(null);
      toast.success("Prompt saved");
    } catch (e) {
      toast.error(
        apiErrorStatus(e) === 409 ? "Someone saved this prompt meanwhile. Reload the page and try again." : extractApiError(e),
      );
    } finally {
      setSaving(false);
    }
  };

  const reset = async () => {
    try {
      const res = await adminApi.resetPrompt(prompt.key);
      onSaved(res.data.result);
      setContent(res.data.result.content);
      setHistory(null);
      toast.success("Back to the default text");
    } catch (e) {
      toast.error(extractApiError(e));
    }
  };

  const loadHistory = async () => {
    try {
      setHistory((await adminApi.promptHistory(prompt.key)).data.result);
    } catch (e) {
      toast.error(extractApiError(e));
    }
  };

  const restore = async (h: AiPromptHistoryEntry) => {
    try {
      const res = await adminApi.restorePrompt(prompt.key, h.id);
      onSaved(res.data.result);
      setContent(res.data.result.content);
      setHistory(null);
      toast.success("Earlier text restored");
    } catch (e) {
      toast.error(extractApiError(e));
    }
  };

  const tryIt = async () => {
    setPreviewing(true);
    setPreview(null);
    try {
      const res = await adminApi.previewPrompt(prompt.key, {
        content,
        sampleText: sample,
        title: sampleTitle,
        summary: sampleSummary,
        fieldType,
      });
      const result = res.data.result;
      setPreview(typeof result === "string" ? result : JSON.stringify(result, null, 2));
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setPreviewing(false);
    }
  };

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-col gap-1">
        <h2 className="font-mono text-base font-semibold">{prompt.key}</h2>
        <p className="text-[13px] text-muted-foreground">
          {prompt.description}{" "}
          {prompt.customized
            ? `Edited${prompt.updatedAt ? ` ${new Date(prompt.updatedAt).toLocaleString()}` : ""}.`
            : "Using the default text."}
        </p>
      </div>

      <label className="field">
        Guidance (editable)
        <textarea
          className="input min-h-56 font-mono text-[13px] leading-relaxed"
          value={content}
          onChange={(e) => setContent(e.target.value)}
          aria-invalid={tooLong || !content.trim() ? true : undefined}
        />
        <span className={`text-xs font-normal ${tooLong ? "text-danger" : "text-muted-foreground"}`}>
          {content.length} / {MAX}
        </span>
      </label>

      {prompt.contract && (
        <div className="field">
          <span>Output format (added by the app, not editable)</span>
          <pre className="whitespace-pre-wrap rounded-[var(--radius)] border border-border bg-surface p-3 font-mono text-xs text-muted-foreground">
            {prompt.contract}
          </pre>
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        <button type="button" className="btn btn-primary" disabled={!dirty || tooLong || !content.trim() || saving} onClick={save}>
          {saving && <Loader2 size={15} className="animate-spin" />}
          Save
        </button>
        {dirty && (
          <button type="button" className="btn btn-ghost" onClick={() => setContent(prompt.content)}>
            Discard changes
          </button>
        )}
        {prompt.customized && (
          <button type="button" className="btn btn-outline" onClick={reset}>
            <RotateCcw size={14} /> Reset to default
          </button>
        )}
        <button type="button" className="btn btn-ghost" onClick={loadHistory}>
          <History size={14} /> History
        </button>
      </div>

      {history && (
        <section className="panel flex flex-col">
          {history.length === 0 && <p className="p-4 text-sm text-muted-foreground">No saved versions yet.</p>}
          {history.map((h) => (
            <div key={h.id} className="flex items-start gap-3 border-b border-border p-4 last:border-0">
              <div className="min-w-0 flex-1">
                <p className="text-xs text-muted-foreground">{new Date(h.createdAt).toLocaleString()}</p>
                <p className="mt-1 line-clamp-3 whitespace-pre-wrap font-mono text-xs">{h.content}</p>
              </div>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => restore(h)}>
                Restore
              </button>
            </div>
          ))}
        </section>
      )}

      <section className="panel flex flex-col gap-4 p-5">
        <div className="flex flex-col gap-1">
          <h3 className="text-sm font-semibold">Try it</h3>
          <p className="text-[13px] text-muted-foreground">
            Runs the feature with the guidance above, saved or not. Each run is a real model call.
          </p>
        </div>
        {usesTitleAndSummary(prompt.key) && (
          <div className="grid gap-3 sm:grid-cols-2">
            <input className="input" value={sampleTitle} onChange={(e) => setSampleTitle(e.target.value)} placeholder="Sample title" />
            <input className="input" value={sampleSummary} onChange={(e) => setSampleSummary(e.target.value)} placeholder="Sample summary" />
          </div>
        )}
        <textarea
          className="input min-h-28"
          value={sample}
          onChange={(e) => setSample(e.target.value)}
          placeholder="Sample text, e.g. a paragraph in Vietnamese"
        />
        <div className="flex flex-wrap items-center gap-3">
          {prompt.key.startsWith("rewrite.") || prompt.key === "system" ? (
            <div className="w-40">
              <Select aria-label="Field" value={fieldType} options={FIELD_TYPES} onValueChange={setFieldType} />
            </div>
          ) : null}
          <button type="button" className="btn btn-brand" disabled={!sample.trim() || previewing || tooLong} onClick={tryIt}>
            {previewing ? <Loader2 size={15} className="animate-spin" /> : <Play size={14} />}
            Run
          </button>
        </div>
        {preview !== null && (
          <pre className="max-h-80 overflow-auto whitespace-pre-wrap rounded-[var(--radius)] bg-surface p-3 text-[13px]">{preview}</pre>
        )}
      </section>
    </div>
  );
}

/** Admin-editable AI prompts (docs/admin-roadmap.md §2). */
export function PromptsView() {
  const [prompts, setPrompts] = useState<AiPrompt[]>([]);
  const [selected, setSelected] = useState<string | null>(null);

  useEffect(() => {
    adminApi
      .prompts()
      .then((res) => {
        setPrompts(res.data.result);
        setSelected((s) => s ?? res.data.result[0]?.key ?? null);
      })
      .catch((e) => toast.error(extractApiError(e)));
  }, []);

  const current = prompts.find((p) => p.key === selected);

  return (
    <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)]">
      <nav className="panel flex h-fit flex-col" aria-label="Prompts">
        {prompts.map((p) => (
          <button
            key={p.key}
            type="button"
            onClick={() => setSelected(p.key)}
            aria-current={selected === p.key ? "true" : undefined}
            className={`flex items-center justify-between gap-2 border-b border-border px-4 py-3 text-left font-mono text-[13px] last:border-0 ${
              selected === p.key ? "bg-surface font-semibold" : "hover:bg-surface/60"
            }`}
          >
            {p.key}
            {p.customized && <span className="size-1.5 shrink-0 rounded-full bg-brand" aria-label="edited" />}
          </button>
        ))}
      </nav>
      {current && (
        <PromptEditor
          key={`${current.key}:${current.version ?? "default"}`}
          prompt={current}
          onSaved={(p) => setPrompts((list) => list.map((x) => (x.key === p.key ? p : x)))}
        />
      )}
    </div>
  );
}
