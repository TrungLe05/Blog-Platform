import { useEffect } from "react";
import { ShieldAlert } from "lucide-react";
import useAuthStore from "@/features/auth/stores/authStore";
import { userApi } from "@/features/user/api/userApi";

/**
 * A warning from an admin, with its reason (docs/admin-roadmap.md §1.1). Reloads /auth/me when the
 * dashboard opens, so a warning given while the person was signed in shows up.
 */
export function AccountNotice() {
  const user = useAuthStore((s) => s.user);
  const setUser = useAuthStore((s) => s.setUser);

  useEffect(() => {
    userApi
      .getMe()
      .then((res) => setUser(res.data.result))
      .catch(() => undefined); // a failed refresh keeps the stored user
  }, [setUser]);

  if (user?.status !== "WARNED") return null;

  return (
    <div role="status" className="flex items-start gap-2.5 border-b border-border bg-warning-soft px-4 py-3 text-sm sm:px-6">
      <ShieldAlert size={18} className="mt-px shrink-0 text-warning" />
      <p>
        <span className="font-semibold text-warning">Your account has a warning from an admin.</span>{" "}
        {user.statusReason && <span className="text-foreground/80">{user.statusReason}</span>}
      </p>
    </div>
  );
}
