import { ConversationResponse } from "@/features/messages/types/message.types";
import Avatar from "@/shared/components/common/Avatar";
import { MessageCirclePlus } from "lucide-react";

function formatTime(iso: string): string {
  const date = new Date(iso);
  const diff = Date.now() - date.getTime();
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return "now";
  if (mins < 60) return `${mins}m`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return date.toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
  return date.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

interface Props {
  conv: ConversationResponse;
  isActive: boolean;
  userId?: string;
  onSelect: (c: ConversationResponse) => void;
}

export default function ConversationItem({ conv, isActive, userId, onSelect }: Props) {
  const unread = conv.unreadCount > 0;
  return (
    <button
      type="button"
      onClick={() => onSelect(conv)}
      aria-current={isActive ? "true" : undefined}
      className={`flex w-full items-center gap-3 px-5 py-3 text-left transition-colors ${
        isActive ? "bg-surface" : "hover:bg-surface/60"
      }`}
    >
      <Avatar src={conv.otherUser.avatarUrl} name={conv.otherUser.fullName} className="size-11" textClassName="text-sm" />
      <span className="flex min-w-0 flex-1 flex-col gap-0.5">
        <span className="flex items-center justify-between gap-2">
          <span className="truncate text-sm font-semibold">{conv.otherUser.fullName}</span>
          {conv.lastMessageAt && (
            <span className="shrink-0 text-xs text-muted-foreground">{formatTime(conv.lastMessageAt)}</span>
          )}
        </span>
        <span className="flex items-center justify-between gap-2">
          {conv.lastMessage ? (
            <span className={`truncate text-[13px] ${unread ? "font-medium text-foreground" : "text-muted-foreground"}`}>
              {`${conv.lastMessageSenderId === userId ? "You: " : ""}${conv.lastMessage}`}
            </span>
          ) : (
            // a hint from the app, styled so it cannot pass for a message the other person sent (U-5)
            <span className="flex min-w-0 items-center gap-1.5 text-[13px] italic text-subtle-foreground">
              <MessageCirclePlus size={13} className="shrink-0" aria-hidden="true" />
              <span className="truncate">No messages yet. Start the conversation.</span>
            </span>
          )}
          {unread && (
            <span className="flex h-5 min-w-5 shrink-0 items-center justify-center rounded-full bg-brand px-1.5 text-[11px] font-semibold text-brand-foreground">
              {conv.unreadCount > 9 ? "9+" : conv.unreadCount}
              <span className="sr-only"> unread</span>
            </span>
          )}
        </span>
      </span>
    </button>
  );
}
