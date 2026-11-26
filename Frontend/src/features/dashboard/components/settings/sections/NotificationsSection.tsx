import { useState } from "react";
import { toast } from "sonner";
import SaveButton from "@/features/dashboard/components/settings/controls/SaveButton";
import Switch from "@/features/dashboard/components/settings/controls/Switch";

// Preferences are not stored by the API yet; this section only collects them.
export default function NotificationsSection() {
  const [notifs, setNotifs] = useState({ followers: true, messages: true, postLikes: false });
  const toggle = (key: keyof typeof notifs) => setNotifs((p) => ({ ...p, [key]: !p[key] }));

  const rows: { key: keyof typeof notifs; label: string; sub: string }[] = [
    { key: "followers", label: "New followers", sub: "When someone follows you" },
    { key: "messages", label: "Messages", sub: "When a mutual follower sends you a message" },
    { key: "postLikes", label: "Likes on your stories", sub: "When someone likes a story you wrote" },
  ];

  return (
    <div className="flex max-w-[520px] flex-col gap-5">
      {rows.map((r) => (
        <div key={r.key} className="flex items-center justify-between gap-4">
          <span className="flex flex-col gap-0.5">
            <span className="text-sm font-medium">{r.label}</span>
            <span className="text-[13px] text-muted-foreground">{r.sub}</span>
          </span>
          <Switch enabled={notifs[r.key]} onChange={() => toggle(r.key)} label={r.label} />
        </div>
      ))}
      <div>
        <SaveButton onClick={() => toast.success("Notification preferences saved.")} label="Save preferences" />
      </div>
    </div>
  );
}
