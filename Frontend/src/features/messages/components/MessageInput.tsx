import { Send, Paperclip, X, FileIcon, Loader2 } from "lucide-react";
import { PendingFile } from "@/features/messages/types/message.types";

interface Props {
  inputText: string;
  isSending: boolean;
  pendingFile: PendingFile | null;
  inputRef: React.RefObject<HTMLInputElement | null>;
  onInputChange: (e: React.ChangeEvent<HTMLInputElement>) => void;
  onSend: () => void;
  onFileSelect: (e: React.ChangeEvent<HTMLInputElement>) => void;
  onClearFile: () => void;
}

export default function MessageInput({
  inputText,
  isSending,
  pendingFile,
  inputRef,
  onInputChange,
  onSend,
  onFileSelect,
  onClearFile,
}: Props) {
  const canSend = (inputText.trim() || pendingFile) && !isSending;

  return (
    <div className="shrink-0 border-t border-border bg-background">
      {pendingFile && (
        <div className="px-4 pt-3">
          <div className="flex items-center gap-3 rounded-xl bg-surface px-3 py-2">
            {pendingFile.isImage ? (
              <img src={pendingFile.previewUrl} alt="" className="size-12 shrink-0 rounded-lg object-cover" />
            ) : (
              <span className="flex size-12 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
                <FileIcon size={20} />
              </span>
            )}
            <span className="min-w-0 flex-1">
              <span className="block truncate text-[13px] font-medium">{pendingFile.file.name}</span>
              <span className="block text-xs text-muted-foreground">{(pendingFile.file.size / 1024).toFixed(1)} KB</span>
            </span>
            <button type="button" onClick={onClearFile} className="icon-btn size-8" aria-label="Remove attachment">
              <X size={15} />
            </button>
          </div>
        </div>
      )}

      <form
        className="flex items-center gap-2 px-3 py-3 sm:px-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (canSend) onSend();
        }}
      >
        <label className="icon-btn cursor-pointer" title="Attach a file">
          <Paperclip size={19} strokeWidth={1.7} />
          <span className="sr-only">Attach a file</span>
          <input
            type="file"
            className="hidden"
            accept="image/*,.pdf,.doc,.docx,.txt,.xlsx,.pptx"
            onChange={onFileSelect}
          />
        </label>
        <input
          ref={inputRef}
          type="text"
          value={inputText}
          onChange={onInputChange}
          placeholder={pendingFile ? "Add a caption" : "Write a message"}
          aria-label="Message"
          className="h-11 min-w-0 flex-1 rounded-full border border-border bg-background px-[18px] text-[15px] outline-none transition-colors placeholder:text-muted-foreground focus:border-brand focus-visible:outline-none"
        />
        <button
          type="submit"
          disabled={!canSend}
          aria-label="Send"
          className="flex size-11 shrink-0 items-center justify-center rounded-full bg-brand text-brand-foreground transition-colors hover:bg-brand-hover disabled:bg-surface-strong disabled:text-subtle-foreground"
        >
          {isSending ? <Loader2 size={17} className="animate-spin" /> : <Send size={17} />}
        </button>
      </form>
    </div>
  );
}
