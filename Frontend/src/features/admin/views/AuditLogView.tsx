import { useEffect, useState } from "react";
import { toast } from "sonner";
import { extractApiError } from "@/shared/api/apiError";
import { adminApi } from "@/features/admin/api/adminApi";
import { AuditLogEntry } from "@/features/admin/types/admin.types";

const ACTION_LABEL: Record<string, string> = {
  USER_WARN: "Warned an account",
  USER_SUSPEND: "Suspended an account",
  USER_REACTIVATE: "Reactivated an account",
  PROMPT_UPDATE: "Edited a prompt",
  PROMPT_RESET: "Reset a prompt",
  BLOG_KEEP: "Kept a story up",
  BLOG_HIDE: "Hid a story",
  BLOG_RESTORE: "Restored a story",
};

function pretty(details: string | null) {
  if (!details) return null;
  try {
    return JSON.stringify(JSON.parse(details), null, 2);
  } catch {
    return details;
  }
}

/** Every admin action, newest first; read only (docs/admin-roadmap.md §1.3). */
export function AuditLogView() {
  const [entries, setEntries] = useState<AuditLogEntry[]>([]);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);

  useEffect(() => {
    adminApi
      .auditLog(page)
      .then((res) => {
        setEntries((list) => (page === 0 ? res.data.result.items : [...list, ...res.data.result.items]));
        setHasNext(res.data.result.hasNext);
      })
      .catch((e) => toast.error(extractApiError(e)));
  }, [page]);

  return (
    <div className="flex flex-col gap-4">
      <div className="panel flex flex-col">
        {entries.length === 0 && <p className="p-8 text-center text-sm text-muted-foreground">No admin actions yet.</p>}
        {entries.map((e) => {
          const details = pretty(e.details);
          return (
            <details key={e.id} className="group border-b border-border last:border-0">
              <summary className="flex cursor-pointer list-none items-center gap-3 px-5 py-3.5 text-sm hover:bg-surface/60">
                <span className="font-medium">{ACTION_LABEL[e.action] ?? e.action}</span>
                <span className="truncate font-mono text-xs text-muted-foreground">
                  {e.targetType?.toLowerCase()} {e.targetId}
                </span>
                <span className="ml-auto shrink-0 text-xs text-muted-foreground">{new Date(e.createdAt).toLocaleString()}</span>
              </summary>
              <div className="px-5 pb-4 text-xs text-muted-foreground">
                <p>Admin: <span className="font-mono">{e.adminId ?? "deleted account"}</span></p>
                {details && <pre className="mt-2 max-h-72 overflow-auto whitespace-pre-wrap rounded-md bg-surface p-3">{details}</pre>}
              </div>
            </details>
          );
        })}
      </div>
      {hasNext && (
        <button type="button" className="btn btn-ghost self-center" onClick={() => setPage((p) => p + 1)}>
          Load more
        </button>
      )}
    </div>
  );
}
