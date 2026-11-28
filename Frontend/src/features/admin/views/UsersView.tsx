import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "sonner";
import { Search, ShieldCheck } from "lucide-react";
import Avatar from "@/shared/components/common/Avatar";
import { Select } from "@/shared/components/ui/select";
import { useDebounce } from "@/shared/hooks/useDebounce";
import { extractApiError } from "@/shared/api/apiError";
import { adminApi } from "@/features/admin/api/adminApi";
import { AccountStatus, AdminUser } from "@/features/admin/types/admin.types";
import { AccountAction, AccountActionDialog } from "@/features/admin/components/AccountActionDialog";
import { StatusBadge } from "@/features/admin/components/StatusBadge";

const STATUS_OPTIONS = [
  { value: "ALL", label: "All accounts" },
  { value: "ACTIVE", label: "Active" },
  { value: "WARNED", label: "Warned" },
  { value: "SUSPENDED", label: "Suspended" },
] as const;

/** Search accounts and warn, suspend or reactivate them (docs/admin-roadmap.md §1.4). */
export function UsersView() {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<(typeof STATUS_OPTIONS)[number]["value"]>("ALL");
  const [page, setPage] = useState(0);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  // loading = the list on screen is not for the current filters yet
  const [loadedKey, setLoadedKey] = useState<string | null>(null);
  const [dialog, setDialog] = useState<{ user: AdminUser; action: AccountAction } | null>(null);
  const debounced = useDebounce(query, 300);

  const requestKey = JSON.stringify([debounced, status, page]);
  const loading = loadedKey !== requestKey;

  useEffect(() => {
    let cancelled = false;
    adminApi
      .users({ q: debounced, status: status === "ALL" ? undefined : (status as AccountStatus), page, size: 20 })
      .then((res) => {
        if (cancelled) return;
        setUsers(res.data.result.items);
        setTotalPages(res.data.result.totalPages);
      })
      .catch((e) => !cancelled && toast.error(extractApiError(e)))
      .finally(() => !cancelled && setLoadedKey(requestKey));
    return () => {
      cancelled = true;
    };
  }, [debounced, status, page, requestKey]);

  const replace = (u: AdminUser) => setUsers((list) => list.map((x) => (x.id === u.id ? u : x)));

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center gap-3">
        <label className="relative min-w-[240px] flex-1">
          <Search size={16} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
          <input
            className="input pl-9"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(0);
            }}
            placeholder="Search by name or email"
            aria-label="Search users"
          />
        </label>
        <div className="w-48">
          <Select
            aria-label="Status"
            value={status}
            options={STATUS_OPTIONS}
            onValueChange={(v) => {
              setStatus(v);
              setPage(0);
            }}
          />
        </div>
      </div>

      <div className="panel overflow-x-auto">
        <table className="w-full min-w-[760px] text-left text-sm">
          <thead className="border-b border-border text-xs text-muted-foreground">
            <tr>
              <th className="px-4 py-3 font-medium">Person</th>
              <th className="px-4 py-3 font-medium">Status</th>
              <th className="px-4 py-3 font-medium">Stories</th>
              <th className="px-4 py-3 font-medium">Joined</th>
              <th className="px-4 py-3 text-right font-medium">Actions</th>
            </tr>
          </thead>
          <tbody>
            {!loading && users.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-10 text-center text-muted-foreground">
                  No accounts match.
                </td>
              </tr>
            )}
            {users.map((u) => (
              <tr key={u.id} className="border-b border-border last:border-0">
                <td className="px-4 py-3">
                  <Link to={`/user/${u.id}`} className="flex min-w-0 items-center gap-3">
                    <Avatar src={u.avatarUrl ?? undefined} name={u.fullName} className="size-9" />
                    <span className="flex min-w-0 flex-col">
                      <span className="flex items-center gap-1.5 truncate font-medium hover:underline">
                        {u.fullName}
                        {u.role === "ADMIN" && <ShieldCheck size={14} className="text-brand" aria-label="Admin" />}
                      </span>
                      <span className="truncate text-xs text-muted-foreground">
                        {u.email} · {u.provider.toLowerCase()}
                        {!u.emailVerified && " · unconfirmed"}
                      </span>
                    </span>
                  </Link>
                </td>
                <td className="px-4 py-3">
                  <div className="flex flex-col items-start gap-1">
                    <StatusBadge value={u.status} />
                    {u.statusReason && (
                      <span className="max-w-[220px] truncate text-xs text-muted-foreground" title={u.statusReason}>
                        {u.statusReason}
                      </span>
                    )}
                    {u.status === "SUSPENDED" && (
                      <span className="text-xs text-muted-foreground">
                        {u.suspendedUntil ? `until ${new Date(u.suspendedUntil).toLocaleDateString()}` : "until lifted"}
                      </span>
                    )}
                  </div>
                </td>
                <td className="px-4 py-3 text-muted-foreground">
                  {u.publishedCount}
                  {u.hiddenCount > 0 && <span className="text-danger"> · {u.hiddenCount} hidden</span>}
                </td>
                <td className="px-4 py-3 text-muted-foreground">{new Date(u.createdAt).toLocaleDateString()}</td>
                <td className="px-4 py-3">
                  {u.role === "ADMIN" ? (
                    <span className="block text-right text-xs text-muted-foreground">Admin</span>
                  ) : (
                    <div className="flex justify-end gap-1.5">
                      {u.status !== "ACTIVE" && (
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setDialog({ user: u, action: "reactivate" })}>
                          Reactivate
                        </button>
                      )}
                      {u.status === "ACTIVE" && (
                        <button type="button" className="btn btn-outline btn-sm" onClick={() => setDialog({ user: u, action: "warn" })}>
                          Warn
                        </button>
                      )}
                      {u.status !== "SUSPENDED" && (
                        <button type="button" className="btn btn-danger btn-sm" onClick={() => setDialog({ user: u, action: "suspend" })}>
                          Suspend
                        </button>
                      )}
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {totalPages > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm">
          <button type="button" className="btn btn-ghost btn-sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
            Previous
          </button>
          <span className="text-muted-foreground">
            {page + 1} / {totalPages}
          </span>
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            Next
          </button>
        </div>
      )}

      <AccountActionDialog
        target={dialog ? { id: dialog.user.id, fullName: dialog.user.fullName } : null}
        action={dialog?.action ?? "warn"}
        onClose={() => setDialog(null)}
        onDone={replace}
      />
    </div>
  );
}
