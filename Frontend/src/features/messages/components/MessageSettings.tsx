import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { FileIcon, Search, X } from "lucide-react";
import { downloadFile } from "@/shared/lib/downloadFile";
import Avatar from "@/shared/components/common/Avatar";
import { ConversationResponse, MessageResponse } from "@/features/messages/types/message.types";

interface Props {
  conv: ConversationResponse;
  messages: MessageResponse[];
  onImageClick: (url: string) => void;
}

type MediaTab = "images" | "files";

function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });
}

/** Side panel: who you're talking to, shared media and a search over loaded messages. */
export default function MessageSettings({ conv, messages, onImageClick }: Props) {
  const [mediaTab, setMediaTab] = useState<MediaTab>("images");
  const [searchQuery, setSearchQuery] = useState("");

  const imageMessages = useMemo(
    () => messages.filter((m) => m.type === "IMAGE" && m.fileUrl && !m.isUploading),
    [messages],
  );
  const fileMessages = useMemo(
    () => messages.filter((m) => m.type === "FILE" && m.fileUrl && !m.isUploading),
    [messages],
  );
  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return [];
    return messages.filter((m) => m.type === "TEXT" && m.content?.toLowerCase().includes(q));
  }, [searchQuery, messages]);

  return (
    <div className="flex flex-1 flex-col gap-8 overflow-y-auto px-5 py-6">
      <div className="flex flex-col items-center gap-1 text-center">
        <Avatar src={conv.otherUser.avatarUrl} name={conv.otherUser.fullName} className="mb-2 size-20" textClassName="text-xl" />
        <p className="text-base font-semibold">{conv.otherUser.fullName}</p>
        <p className="text-[13px] text-muted-foreground">{conv.otherUser.email}</p>
        <Link to={`/user/${conv.otherUser.id}`} className="btn btn-outline btn-sm mt-3">
          View profile
        </Link>
      </div>

      <section className="flex flex-col gap-3">
        <h3 className="text-sm font-semibold">Search in conversation</h3>
        <label className="flex h-10 items-center gap-2 rounded-full bg-surface px-3.5 text-muted-foreground">
          <Search size={15} aria-hidden="true" />
          <input
            type="search"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search messages"
            aria-label="Search messages"
            className="min-w-0 flex-1 bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground focus-visible:outline-none"
          />
          {searchQuery && (
            <button type="button" onClick={() => setSearchQuery("")} aria-label="Clear search" className="hover:text-foreground">
              <X size={14} />
            </button>
          )}
        </label>
        {searchQuery.trim() &&
          (searchResults.length === 0 ? (
            <p className="py-3 text-center text-[13px] text-muted-foreground">No messages match</p>
          ) : (
            <ul className="flex max-h-60 flex-col overflow-y-auto">
              {searchResults.map((m) => (
                <li key={m.id} className="border-b border-border py-2.5 last:border-0">
                  <p className="line-clamp-2 text-[13px]">{m.content}</p>
                  <p className="mt-0.5 text-[11px] text-muted-foreground">{formatDate(m.createdAt)}</p>
                </li>
              ))}
            </ul>
          ))}
        <p className="text-xs text-muted-foreground">Searches the messages loaded so far.</p>
      </section>

      <section className="flex flex-col gap-3">
        <div className="tabs" role="tablist" aria-label="Shared media">
          {(["images", "files"] as MediaTab[]).map((tab) => (
            <button
              key={tab}
              type="button"
              role="tab"
              aria-selected={mediaTab === tab}
              onClick={() => setMediaTab(tab)}
              className="tab py-2.5"
            >
              {tab === "images" ? `Images ${imageMessages.length}` : `Files ${fileMessages.length}`}
            </button>
          ))}
        </div>

        {mediaTab === "images" ? (
          imageMessages.length === 0 ? (
            <p className="py-6 text-center text-[13px] text-muted-foreground">No images yet</p>
          ) : (
            <div className="grid grid-cols-3 gap-1.5">
              {imageMessages.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => onImageClick(m.fileUrl!)}
                  aria-label={m.fileName ?? "Open image"}
                  className="aspect-square overflow-hidden rounded-md"
                >
                  <img src={m.fileUrl} alt="" className="size-full object-cover transition-opacity hover:opacity-85" />
                </button>
              ))}
            </div>
          )
        ) : fileMessages.length === 0 ? (
          <p className="py-6 text-center text-[13px] text-muted-foreground">No files yet</p>
        ) : (
          <div className="flex flex-col">
            {fileMessages.map((m) => (
              <button
                key={m.id}
                type="button"
                onClick={() => downloadFile(m.fileUrl!, m.fileName ?? "file")}
                className="flex items-center gap-3 rounded-lg px-2 py-2.5 text-left transition-colors hover:bg-surface"
              >
                <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
                  <FileIcon size={15} />
                </span>
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[13px] font-medium">{m.fileName ?? "File"}</span>
                  <span className="block text-[11px] text-muted-foreground">
                    {m.fileSize != null ? `${(m.fileSize / 1024).toFixed(1)} KB · ` : ""}
                    {formatDate(m.createdAt)}
                  </span>
                </span>
              </button>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
