import { ExternalLink } from "lucide-react";
import { AdminStats, DayCount } from "@/features/admin/types/admin.types";

function DailyBars({ title, data }: { title: string; data: DayCount[] }) {
  const max = Math.max(1, ...data.map((d) => d.count));
  const total = data.reduce((s, d) => s + d.count, 0);
  return (
    <section className="panel flex flex-col gap-4 p-6">
      <div className="flex items-baseline justify-between gap-3">
        <h2 className="text-base font-semibold">{title}</h2>
        <span className="text-[13px] text-muted-foreground">{total} in 14 days</span>
      </div>
      <div className="flex h-36 items-end gap-1.5 border-b border-border" role="img" aria-label={`${title}: ${total} in 14 days`}>
        {data.map((d) => (
          <div
            key={d.day}
            title={`${d.day}: ${d.count}`}
            className="min-h-0.5 flex-1 rounded-t-[3px] bg-brand"
            style={{ height: `${(d.count / max) * 100}%` }}
          />
        ))}
      </div>
      <div className="flex justify-between text-[11px] text-muted-foreground">
        <span>{data[0]?.day.slice(5)}</span>
        <span>{data[data.length - 1]?.day.slice(5)}</span>
      </div>
    </section>
  );
}

/** Business numbers (docs/admin-roadmap.md §4.1); system metrics are in the Metrics tab and Grafana. */
export function OverviewView({
  stats,
  onOpenQueue,
  onOpenMetrics,
}: {
  stats: AdminStats;
  onOpenQueue: () => void;
  onOpenMetrics: () => void;
}) {
  const kpis = [
    { label: "Users", value: stats.usersTotal, sub: `+${stats.usersNew7d} this week` },
    { label: "Published stories", value: stats.blogsPublished, sub: `+${stats.blogsPublished7d} this week` },
    { label: "Open reports", value: stats.reportsOpen, sub: `${stats.userReports7d} from readers this week`, action: true },
    {
      label: "Stories in review",
      value: stats.blogsFlagged + stats.blogsHidden,
      sub: `${stats.blogsFlagged} flagged · ${stats.blogsHidden} hidden · ${stats.blogsPending} checking`,
    },
    { label: "Warned / suspended", value: stats.usersWarned + stats.usersSuspended, sub: `${stats.usersWarned} warned · ${stats.usersSuspended} suspended` },
    {
      label: "AI calls since restart",
      value: stats.aiRequests,
      sub: `${stats.aiErrors} failed · ${stats.aiMeanSeconds.toFixed(1)} s average`,
    },
  ];

  return (
    <div className="flex flex-col gap-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {kpis.map((k) => (
          <div key={k.label} className="panel flex flex-col gap-1.5 p-5">
            <span className="text-[13px] text-muted-foreground">{k.label}</span>
            <span className="text-[30px] font-bold tracking-tight">{k.value.toLocaleString()}</span>
            <span className="flex items-center justify-between gap-2 text-xs text-muted-foreground">
              {k.sub}
              {k.action && k.value > 0 && (
                <button type="button" className="font-medium text-brand hover:underline" onClick={onOpenQueue}>
                  Review
                </button>
              )}
            </span>
          </div>
        ))}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <DailyBars title="Sign-ups" data={stats.signups} />
        <DailyBars title="Published stories" data={stats.publications} />
      </div>

      <section className="panel flex flex-wrap items-center justify-between gap-3 p-5">
        <div className="flex flex-col gap-1">
          <h2 className="text-base font-semibold">System metrics</h2>
          <p className="text-[13px] text-muted-foreground">
            Requests, latency, errors, AI calls, JVM memory and database connections for the last 24 hours are in the
            Metrics tab; Grafana keeps the long history.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button type="button" className="btn btn-primary" onClick={onOpenMetrics}>
            Open metrics
          </button>
          {stats.grafanaUrl ? (
            <a href={stats.grafanaUrl} target="_blank" rel="noreferrer" className="btn btn-outline">
              Open Grafana <ExternalLink size={14} />
            </a>
          ) : (
            <span className="text-[13px] text-muted-foreground">Set GRAFANA_URL on the server to link Grafana here.</span>
          )}
        </div>
      </section>
    </div>
  );
}
