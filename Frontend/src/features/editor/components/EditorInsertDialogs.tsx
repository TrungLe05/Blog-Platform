import { useState } from "react";
import { Link2, Video } from "lucide-react";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/shared/components/ui/dialog";
import { formatStart, parseVideoInput, youtubeId } from "@/features/editor/lib/videoEmbed";

// ── Video ──────────────────────────────────────────────────────────

interface VideoDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onInsert: (video: { src: string; start?: number }) => void;
}

/** Paste a YouTube link or its <iframe> embed code; shows the thumbnail before inserting. */
export function VideoDialog({ open, onOpenChange, onInsert }: VideoDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="gap-5 p-6 sm:max-w-lg">
        {/* Remounted on every open, so the field starts empty */}
        {open && <VideoForm onCancel={() => onOpenChange(false)} onInsert={onInsert} />}
      </DialogContent>
    </Dialog>
  );
}

function VideoForm({ onCancel, onInsert }: { onCancel: () => void; onInsert: VideoDialogProps["onInsert"] }) {
  const [input, setInput] = useState("");
  const video = parseVideoInput(input);
  const id = video ? youtubeId(video.src) : null;
  const valid = !!video && !!id;
  const showError = input.trim().length > 0 && !valid;

  const submit = () => {
    if (video && valid) onInsert(video);
  };

  return (
    <>
      <DialogHeader className="gap-1.5">
        <DialogTitle className="flex items-center gap-2 text-base font-semibold">
          <Video size={18} className="text-brand" /> Embed a YouTube video
        </DialogTitle>
        <DialogDescription className="text-[13px] text-muted-foreground">
          Paste the video link, or the code from YouTube's Share › Embed. A start time in the link is kept.
        </DialogDescription>
      </DialogHeader>

      <label className="field">
        Link or embed code
        <textarea
          autoFocus
          rows={3}
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              submit();
            }
          }}
          placeholder={'https://youtu.be/…   or   <iframe src="https://www.youtube.com/embed/…"></iframe>'}
          aria-invalid={showError || undefined}
          aria-describedby="video-input-help"
          className="input resize-none font-mono text-[13px]"
        />
        <span id="video-input-help" className={showError ? "field-error" : "text-xs font-normal text-muted-foreground"}>
          {showError ? "That doesn't look like a YouTube link or embed code." : "Works with youtube.com, youtu.be and Shorts links."}
        </span>
      </label>

      {valid && (
        <div className="flex items-center gap-3 rounded-lg border border-border p-2.5">
          <img
            src={`https://i.ytimg.com/vi/${id}/mqdefault.jpg`}
            alt=""
            className="aspect-video w-32 shrink-0 rounded-md bg-surface object-cover"
          />
          <div className="flex min-w-0 flex-col gap-0.5 text-[13px]">
            <span className="font-medium">YouTube video</span>
            <span className="truncate font-mono text-xs text-muted-foreground">{id}</span>
            {video?.start ? <span className="text-xs text-muted-foreground">Starts at {formatStart(video.start)}</span> : null}
          </div>
        </div>
      )}

      <DialogFooter className="m-0 flex-row justify-end gap-2 border-0 bg-transparent p-0">
        <button type="button" className="btn btn-ghost" onClick={onCancel}>
          Cancel
        </button>
        <button type="button" className="btn btn-primary" disabled={!valid} onClick={submit}>
          Embed video
        </button>
      </DialogFooter>
    </>
  );
}

// ── Link ───────────────────────────────────────────────────────────

interface LinkDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** href of the link under the cursor, when editing one */
  initialUrl: string;
  /** true when text is selected: the link wraps it, so no "text" field is needed */
  hasSelection: boolean;
  onApply: (href: string, text?: string) => void;
  onRemove: () => void;
}

/** "example.com" → "https://example.com"; returns null for anything that is not http(s) or mailto. */
function normalizeUrl(value: string): string | null {
  const v = value.trim();
  if (!v) return null;
  const withScheme = /^[a-z][a-z0-9+.-]*:/i.test(v) ? v : `https://${v}`;
  try {
    const url = new URL(withScheme);
    if (!["http:", "https:", "mailto:"].includes(url.protocol)) return null;
    if (url.protocol !== "mailto:" && !url.hostname.includes(".") && url.hostname !== "localhost") return null;
    return url.toString();
  } catch {
    return null;
  }
}

export function LinkDialog({ open, onOpenChange, initialUrl, hasSelection, onApply, onRemove }: LinkDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="gap-5 p-6 sm:max-w-md">
        {open && (
          <LinkForm
            initialUrl={initialUrl}
            hasSelection={hasSelection}
            onCancel={() => onOpenChange(false)}
            onApply={onApply}
            onRemove={onRemove}
          />
        )}
      </DialogContent>
    </Dialog>
  );
}

function LinkForm({
  initialUrl,
  hasSelection,
  onCancel,
  onApply,
  onRemove,
}: Omit<LinkDialogProps, "open" | "onOpenChange"> & { onCancel: () => void }) {
  const [url, setUrl] = useState(initialUrl);
  const [text, setText] = useState("");
  const href = normalizeUrl(url);
  const showError = url.trim().length > 0 && !href;
  const editing = !!initialUrl;

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (href) onApply(href, hasSelection ? undefined : text.trim() || undefined);
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-5">
      <DialogHeader className="gap-1.5">
        <DialogTitle className="flex items-center gap-2 text-base font-semibold">
          <Link2 size={18} className="text-brand" /> {editing ? "Edit link" : "Add a link"}
        </DialogTitle>
        <DialogDescription className="text-[13px] text-muted-foreground">
          {hasSelection ? "The selected text becomes the link." : "Nothing is selected, so the link is inserted as new text."}
        </DialogDescription>
      </DialogHeader>

      <label className="field">
        URL
        <input
          autoFocus
          type="text"
          inputMode="url"
          value={url}
          onChange={(e) => setUrl(e.target.value)}
          placeholder="https://example.com/article"
          aria-invalid={showError || undefined}
          className="input"
        />
        {showError && <span className="field-error">Enter a web address (https://…) or a mailto: link.</span>}
      </label>

      {!hasSelection && (
        <label className="field">
          Text to display <span className="font-normal text-muted-foreground">(optional)</span>
          <input
            type="text"
            value={text}
            onChange={(e) => setText(e.target.value)}
            placeholder="Defaults to the URL"
            className="input"
          />
        </label>
      )}

      <DialogFooter className="m-0 flex-row items-center gap-2 border-0 bg-transparent p-0 sm:justify-between">
        {editing ? (
          <button type="button" className="btn btn-danger mr-auto px-3" onClick={onRemove}>
            Remove link
          </button>
        ) : (
          <span className="mr-auto" />
        )}
        <button type="button" className="btn btn-ghost" onClick={onCancel}>
          Cancel
        </button>
        <button type="submit" className="btn btn-primary" disabled={!href}>
          {editing ? "Save" : "Add link"}
        </button>
      </DialogFooter>
    </form>
  );
}
