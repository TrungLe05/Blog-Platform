// components/common/NotificationBell.tsx
import {
  Bell,
  LucideIcon,
  MessageCircleHeart,
  MessageSquare,
  UserPlus,
} from "lucide-react";
import { useEffect, useRef, useState } from "react";
import useWebSocketStore, {
  NotificationPayload,
} from "@/shared/realtime/websocketStore";
import { useNavigate } from "react-router-dom";
import Avatar from "@/shared/components/common/Avatar";

type NotificationType = "FOLLOW" | "CHAT_UNLOCKED" | "NEW_MESSAGE";

function getMessage(n: NotificationPayload) {
  switch (n.type) {
    case "FOLLOW":
      return `${n.fromUserName} started following you`;
    case "CHAT_UNLOCKED":
      return `${n.fromUserName} followed you back. You can now message each other.`;
    case "NEW_MESSAGE": {
      const count = n.messageCount ?? 1;
      return count > 1
        ? `${n.fromUserName} sent you ${count} messages`
        : `${n.fromUserName} sent you a message`;
    }
    default:
      return "You have a new notification";
  }
}

const NOTIFICATION_ICON_MAP: Record<NotificationType, LucideIcon> = {
  FOLLOW: UserPlus, // có người theo dõi bạn
  CHAT_UNLOCKED: MessageCircleHeart, // mở khóa trò chuyện
  NEW_MESSAGE: MessageSquare, // tin nhắn mới (thay vì Bell để phân biệt rõ với default)
};

function getIcon(type: string, className = "w-5 h-5") {
  const Icon = NOTIFICATION_ICON_MAP[type as NotificationType] ?? Bell;
  return <Icon className={className} />;
}

/**
 * Where a notification leads (audit 28/11 U-4): a follow opens the follower's profile, an unlocked
 * chat or a message opens the conversation. null = not clickable.
 */
function targetOf(n: NotificationPayload): { to: string; state?: Record<string, string> } | null {
  switch (n.type) {
    case "FOLLOW":
      return n.fromUserId ? { to: `/user/${n.fromUserId}` } : null;
    case "CHAT_UNLOCKED":
      return n.fromUserId ? { to: "/messages", state: { focusUserId: n.fromUserId } } : null;
    case "NEW_MESSAGE":
      return n.conversationId ? { to: "/messages", state: { focusConversationId: n.conversationId } } : null;
    default:
      return null;
  }
}

function timeAgo(timestamp: string) {
  const diff = Date.now() - new Date(timestamp).getTime();
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return "just now";
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  return `${Math.floor(hrs / 24)}d ago`;
}

export function NotificationBell() {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const { notifications, unreadCount, clearUnread } = useWebSocketStore();
  const navigate = useNavigate();
  // Đóng khi click ngoài
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", handler);
    return () => document.removeEventListener("mousedown", handler);
  }, []);

  const handleOpen = () => {
    setOpen((o) => !o);
    if (!open) clearUnread(); // clear badge khi mở
  };

  return (
    <div ref={ref} className="relative">
      <button
        aria-label={unreadCount > 0 ? `Notifications, ${unreadCount} unread` : "Notifications"}
        aria-expanded={open}
        onClick={handleOpen}
        className="icon-btn relative"
      >
        <Bell size={20} strokeWidth={1.6} />
        {unreadCount > 0 && (
          <span className="absolute right-1.5 top-1.5 flex min-w-4 items-center justify-center rounded-full bg-brand px-1 text-[10px] font-semibold leading-4 text-brand-foreground">
            {unreadCount > 9 ? "9+" : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-full z-50 mt-2 w-[min(22rem,calc(100vw-2rem))] overflow-hidden rounded-xl border border-border bg-popover shadow-[0_8px_30px_rgb(0_0_0/0.10)]">
          <div className="flex items-center justify-between border-b border-border px-4 py-3">
            <span className="text-sm font-semibold">Notifications</span>
            {notifications.length > 0 && (
              <span className="text-xs text-muted-foreground">{notifications.length} total</span>
            )}
          </div>

          <div className="max-h-96 overflow-y-auto">
            {notifications.length === 0 ? (
              <div className="flex flex-col items-center gap-2 py-12 text-muted-foreground">
                <Bell size={24} strokeWidth={1.5} />
                <p className="text-sm">No notifications yet</p>
              </div>
            ) : (
              notifications.map((n, i) => {
                const target = targetOf(n);
                const body = (
                  <>
                    <span className="relative shrink-0">
                      <Avatar src={n.fromAvatarUrl} name={n.fromUserName} className="size-9" />
                      <span className="absolute -bottom-1 -right-1 flex size-5 items-center justify-center rounded-full border-2 border-popover bg-brand-soft text-brand">
                        {getIcon(n.type, "size-3")}
                      </span>
                    </span>
                    <span className="min-w-0 flex-1">
                      <span className="block text-sm leading-snug">{getMessage(n)}</span>
                      <span className="mt-1 block text-xs text-muted-foreground">{timeAgo(n.timestamp)}</span>
                    </span>
                  </>
                );
                return target ? (
                  <button
                    key={i}
                    className="flex w-full items-start gap-3 border-b border-border px-4 py-3 text-left transition-colors last:border-0 hover:bg-surface"
                    onClick={() => {
                      // the badge was cleared when the menu opened; close it and go
                      setOpen(false);
                      navigate(target.to, target.state ? { state: target.state } : undefined);
                    }}
                  >
                    {body}
                  </button>
                ) : (
                  <div key={i} className="flex items-start gap-3 border-b border-border px-4 py-3 last:border-0">
                    {body}
                  </div>
                );
              })
            )}
          </div>
        </div>
      )}
    </div>
  );
}
