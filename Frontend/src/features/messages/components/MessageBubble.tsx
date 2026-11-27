import { CheckCheck, Check, FileIcon, Loader2 } from "lucide-react";
import { downloadFile } from "@/shared/lib/downloadFile";
import { MessageResponse } from "@/features/messages/types/message.types";

function formatTime(iso: string): string {
  const date = new Date(iso);
  const sameDay = date.toDateString() === new Date().toDateString();
  const time = date.toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
  return sameDay ? time : `${date.toLocaleDateString(undefined, { month: "short", day: "numeric" })}, ${time}`;
}

interface Props {
  msg: MessageResponse;
  isLast: boolean;
  userId?: string;
  onImageClick: (url: string) => void;
}

export default function MessageBubble({
  msg,
  isLast,
  userId,
  onImageClick,
}: Props) {
  const isMine = msg.senderId === userId;
  const isLastMine = isMine && isLast;
  const isUploading = !!msg.isUploading;

  return (
    <div className={`mb-2.5 flex ${isMine ? "justify-end" : "justify-start"}`}>
      <div className={`flex max-w-[78%] flex-col gap-1 sm:max-w-[62%] ${isMine ? "items-end" : "items-start"}`}>
        {msg.type === "IMAGE" && msg.fileUrl ? (
          <div className="flex flex-col gap-1">
            <button
              type="button"
              onClick={() => !isUploading && onImageClick(msg.fileUrl!)}
              aria-label="Open image"
              className={`relative block overflow-hidden rounded-xl ${isUploading ? "cursor-default" : "cursor-zoom-in"}`}
            >
              <img
                src={msg.fileUrl}
                alt={msg.fileName ?? "Image"}
                className={`block max-h-80 max-w-64 object-cover transition-opacity ${isUploading ? "opacity-60" : "hover:opacity-95"}`}
              />
              {isUploading && (
                <span className="absolute inset-0 flex items-center justify-center bg-black/30">
                  <Loader2 size={24} className="animate-spin text-white" />
                </span>
              )}
            </button>
            {msg.content && (
              <p
                className={`px-3.5 py-2.5 text-[15px] leading-snug ${
                  isMine
                    ? "rounded-2xl rounded-br-md bg-foreground text-background"
                    : "rounded-2xl rounded-bl-md border border-border bg-background"
                }`}
              >
                {msg.content}
              </p>
            )}
          </div>
        ) : msg.type === "FILE" && msg.fileUrl ? (
          <button
            type="button"
            onClick={() => !isUploading && downloadFile(msg.fileUrl!, msg.fileName ?? "file")}
            disabled={isUploading}
            className={`flex w-full items-center gap-3 rounded-2xl border px-3.5 py-3 text-left transition-colors ${
              isMine ? "border-foreground bg-foreground text-background" : "border-border bg-background hover:bg-surface"
            } ${isUploading ? "opacity-70" : ""}`}
          >
            <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
              {isUploading ? <Loader2 size={16} className="animate-spin" /> : <FileIcon size={16} />}
            </span>
            <span className="min-w-0">
              <span className="block max-w-44 truncate text-[13px] font-medium">{msg.fileName ?? "File"}</span>
              {msg.fileSize != null && (
                <span className="block text-xs opacity-70">
                  {isUploading ? "Uploading…" : `${(msg.fileSize / 1024).toFixed(1)} KB`}
                </span>
              )}
            </span>
          </button>
        ) : (
          <p
            className={`whitespace-pre-wrap break-words px-3.5 py-2.5 text-[15px] leading-snug ${
              isMine
                ? "rounded-2xl rounded-br-md bg-foreground text-background"
                : "rounded-2xl rounded-bl-md border border-border bg-background"
            }`}
          >
            {msg.content}
          </p>
        )}

        <span className="flex items-center gap-1 text-[11px] text-muted-foreground">
          {formatTime(msg.createdAt)}
          {isLastMine &&
            (msg.isRead ? (
              <span className="flex items-center gap-0.5 text-brand">
                · <CheckCheck size={12} /> Seen
              </span>
            ) : (
              <span className="flex items-center gap-0.5">
                · <Check size={12} /> Sent
              </span>
            ))}
        </span>
      </div>
    </div>
  );
}
