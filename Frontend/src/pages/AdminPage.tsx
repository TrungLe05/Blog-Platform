import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { ShieldAlert } from "lucide-react";
import Logo from "@/shared/components/common/Logo";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import { NotificationBell } from "@/features/notifications/components/NotificationBell";
import { AvatarDropdown } from "@/features/auth/components/AvatarDropdown";
import { adminApi } from "@/features/admin/api/adminApi";
import { ADMIN_2FA_REQUIRED, AdminStats } from "@/features/admin/types/admin.types";
import { OverviewView } from "@/features/admin/views/OverviewView";
import { ModerationView } from "@/features/admin/views/ModerationView";
import { UsersView } from "@/features/admin/views/UsersView";
import { PromptsView } from "@/features/admin/views/PromptsView";
import { AuditLogView } from "@/features/admin/views/AuditLogView";
import { MetricsView } from "@/features/admin/views/MetricsView";
import { apiErrorCode, extractApiError } from "@/shared/api/apiError";
import { useSeo } from "@/shared/lib/seo";

const TABS = [
  { key: "overview", label: "Overview" },
  { key: "metrics", label: "Metrics" },
  { key: "moderation", label: "Moderation" },
  { key: "users", label: "Users" },
  { key: "prompts", label: "AI prompts" },
  { key: "audit", label: "Audit log" },
] as const;

type Tab = (typeof TABS)[number]["key"];

/** /admin (docs/admin-roadmap.md §1.4, §4.1); AdminRoute lets only ADMIN accounts in. */
export default function AdminPage() {
  useSeo({ title: "Admin", noindex: true });
  const [params, setParams] = useSearchParams();
  const tab: Tab = TABS.some((t) => t.key === params.get("tab")) ? (params.get("tab") as Tab) : "overview";
  const [stats, setStats] = useState<AdminStats | null>(null);
  const [blocked, setBlocked] = useState<"2fa" | "error" | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    // the stats call also tells whether this admin may use the area at all (2FA)
    adminApi
      .stats()
      .then((res) => setStats(res.data.result))
      .catch((e) => {
        if (apiErrorCode(e) === ADMIN_2FA_REQUIRED) setBlocked("2fa");
        else {
          setError(extractApiError(e));
          setBlocked("error");
        }
      });
  }, [tab]);

  const go = (t: Tab) => setParams({ tab: t }, { replace: true });

  return (
    <div className="flex min-h-screen flex-col bg-background text-foreground">
      <header className="z-40 flex h-15 shrink-0 items-center justify-between border-b border-border px-4 sm:px-6">
        <div className="flex items-center gap-3">
          <Logo />
          <span className="rounded-full bg-surface px-2.5 py-0.5 text-xs font-medium text-muted-foreground">Admin</span>
        </div>
        <div className="flex items-center gap-1">
          <Link to="/dashboard" className="btn btn-ghost btn-sm hidden sm:inline-flex">
            Back to writing
          </Link>
          <NotificationBell />
          <div className="ml-2">
            <AvatarDropdown />
          </div>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-[1240px] flex-1 flex-col gap-6 px-5 py-8 sm:px-8">
        <h1 className="text-[32px] font-bold tracking-tight">Admin</h1>

        {blocked === "2fa" ? (
          <div className="panel flex flex-col items-start gap-3 p-8">
            <ShieldAlert size={28} className="text-warning" />
            <h2 className="text-lg font-semibold">Turn on two-factor authentication first</h2>
            <p className="max-w-[560px] text-sm text-muted-foreground">
              Admin accounts can change other people's accounts and the AI prompts, so the admin area only opens with
              two-factor authentication on.
            </p>
            <Link to="/dashboard?view=settings" className="btn btn-primary mt-1">
              Open security settings
            </Link>
          </div>
        ) : blocked === "error" ? (
          <p className="text-sm text-danger">{error}</p>
        ) : (
          <>
            <nav className="tabs" role="tablist" aria-label="Admin sections">
              {TABS.map((t) => (
                <button key={t.key} type="button" role="tab" aria-selected={tab === t.key} className="tab" onClick={() => go(t.key)}>
                  {t.label}
                  {t.key === "moderation" && stats && stats.reportsOpen > 0 && (
                    <span className="ml-1.5 rounded-full bg-warning-soft px-1.5 text-[11px] font-semibold text-warning">
                      {stats.reportsOpen}
                    </span>
                  )}
                </button>
              ))}
            </nav>

            {tab === "overview" && (stats ? <OverviewView stats={stats} onOpenQueue={() => go("moderation")} onOpenMetrics={() => go("metrics")} /> : <LoadingSpinner />)}
            {tab === "metrics" && <MetricsView grafanaUrl={stats?.grafanaUrl} />}
            {tab === "moderation" && <ModerationView />}
            {tab === "users" && <UsersView />}
            {tab === "prompts" && <PromptsView />}
            {tab === "audit" && <AuditLogView />}
          </>
        )}
      </main>
    </div>
  );
}
