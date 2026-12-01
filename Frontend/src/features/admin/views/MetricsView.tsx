import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { ExternalLink, RefreshCw, X } from "lucide-react";
import { adminApi } from "@/features/admin/api/adminApi";
import { MetricsLineChart } from "@/features/admin/components/MetricsLineChart";
import {
  EndpointRow,
  MetricsQuery,
  MetricsRange,
  StatusClass,
  SystemMetrics,
} from "@/features/admin/types/admin.types";
import { Select } from "@/shared/components/ui/select";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import { extractApiError } from "@/shared/api/apiError";
import { cn } from "@/shared/lib/utils";

const RANGES: MetricsRange[] = ["15m", "1h", "3h", "6h", "12h", "24h"];
const STATUSES: StatusClass[] = ["2xx", "3xx", "4xx", "5xx"];
const ALL = "__all";
const REFRESH_OPTIONS = [
  { value: "0", label: "Auto-refresh off" },
  { value: "30", label: "Every 30 s" },
  { value: "60", label: "Every minute" },
  { value: "300", label: "Every 5 minutes" },
] as const;
type RefreshValue = (typeof REFRESH_OPTIONS)[number]["value"];

// ── formatting ───────────────────────────────────────────────

const fmtSeconds = (s: number) => (s < 1 ? `${Math.round(s * 1000)} ms` : `${s.toFixed(s < 10 ? 2 : 1)} s`);
const fmtRate = (v: number) => (v === 0 ? "0" : v < 0.01 ? v.toExponential(1) : v < 10 ? v.toFixed(2) : v.toFixed(0));
const fmtCount = (v: number) => (Number.isInteger(v) ? v.toLocaleString() : v.toFixed(1));
const MB = 1048576;
const fmtMb = (b: number) => `${Math.round(b / MB)} MB`;
const fmtMbValue = (mb: number) => `${mb.toLocaleString(undefined, { maximumFractionDigits: 1 })} MB`;
const fmtPercent = (v: number) => `${(v * 100).toFixed(v < 0.1 ? 1 : 0)}%`;
const fmtOpt = <T,>(v: T | null | undefined, f: (x: T) => string) => (v == null ? "–" : f(v));

// ── colour slots: fixed per entity, so a filter never repaints a series ──

const fixedSlots = (order: string[]) => (key: string) => {
  const i = order.indexOf(key);
  if (i >= 0) return i;
  let h = 0;
  for (const c of key) h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return h % 6;
};
const STATUS_SLOT = fixedSlots(["2xx", "5xx", "3xx", "4xx"]);
const OUTCOME_SLOT = fixedSlots(["ok", "error"]);
const QUANTILE_SLOT = fixedSlots(["p50", "p95", "p99", "mean"]);
const LOGIN_SLOT = fixedSlots(["OK", "INVALID_CREDENTIALS", "OTP_REQUIRED", "EMAIL_NOT_VERIFIED", "ACCOUNT_SUSPENDED"]);
const PAIR_SLOT = fixedSlots(["used", "max"]);

const stepLabel = (s: number) => (s < 60 ? `${s} s` : s < 3600 ? `${Math.round(s / 60)} min` : `${(s / 3600).toFixed(1)} h`);

type SortKey = "count" | "errors" | "p95" | "mean";

function useMetricsQuery(): [MetricsQuery, (patch: Partial<MetricsQuery>) => void, () => void] {
  const [params, setParams] = useSearchParams();
  const query: MetricsQuery = {
    range: RANGES.includes(params.get("range") as MetricsRange) ? (params.get("range") as MetricsRange) : "1h",
    uri: params.get("uri") ?? undefined,
    method: params.get("method") ?? undefined,
    status: STATUSES.includes(params.get("status") as StatusClass) ? (params.get("status") as StatusClass) : undefined,
    includeInternal: params.get("internal") === "1",
    feature: params.get("feature") ?? undefined,
  };
  const update = (patch: Partial<MetricsQuery>) =>
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        const set = (k: string, v: string | undefined) => (v ? next.set(k, v) : next.delete(k));
        if ("range" in patch) set("range", patch.range);
        if ("uri" in patch) set("uri", patch.uri);
        if ("method" in patch) set("method", patch.method);
        if ("status" in patch) set("status", patch.status);
        if ("feature" in patch) set("feature", patch.feature);
        if ("includeInternal" in patch) set("internal", patch.includeInternal ? "1" : undefined);
        return next;
      },
      { replace: true },
    );
  const reset = () => update({ uri: undefined, method: undefined, status: undefined, feature: undefined, includeInternal: false });
  return [query, update, reset];
}

/**
 * The Grafana dashboard's panels (deploy/grafana/codequill-dashboard.json), drawn in the app from the
 * backend's own samples of the Prometheus registry. Filters live in the URL so a view can be shared.
 */
export function MetricsView({ grafanaUrl }: { grafanaUrl?: string | null }) {
  const [query, update, reset] = useMetricsQuery();
  const [data, setData] = useState<SystemMetrics | null>(null);
  const [error, setError] = useState("");
  const [refresh, setRefresh] = useState<RefreshValue>("60");
  const [updatedAt, setUpdatedAt] = useState<Date | null>(null);
  const [sort, setSort] = useState<SortKey>("count");
  // a manual or automatic refresh bumps `tick`; `loadedKey` says which request the data on screen answers
  const [tick, setTick] = useState(0);
  const [loadedKey, setLoadedKey] = useState("");

  const { range, uri, method, status, includeInternal, feature } = query;
  const requestKey = JSON.stringify([range, uri, method, status, includeInternal, feature, tick]);
  const loading = loadedKey !== requestKey;

  useEffect(() => {
    let cancelled = false;
    adminApi
      .metrics({ range, uri, method, status, includeInternal, feature })
      .then((res) => {
        if (cancelled) return;
        setData(res.data.result);
        setError("");
        setUpdatedAt(new Date());
      })
      .catch((e) => !cancelled && setError(extractApiError(e)))
      .finally(() => !cancelled && setLoadedKey(requestKey));
    return () => {
      cancelled = true;
    };
    // requestKey covers every input of the request
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requestKey]);

  const load = useCallback(() => setTick((t) => t + 1), []);

  useEffect(() => {
    const seconds = Number(refresh);
    if (!seconds) return;
    const id = window.setInterval(() => {
      if (document.visibilityState === "visible") load();
    }, seconds * 1000);
    return () => window.clearInterval(id);
  }, [refresh, load]);

  const filtered = Boolean(uri || method || status || feature || includeInternal);

  const endpointOptions = useMemo(
    () => [{ value: ALL, label: "All endpoints" }, ...(data?.options.uris ?? []).map((u) => ({ value: u, label: u }))],
    [data?.options.uris],
  );
  const methodOptions = useMemo(
    () => [{ value: ALL, label: "All methods" }, ...(data?.options.methods ?? []).map((m) => ({ value: m, label: m }))],
    [data?.options.methods],
  );
  const featureOptions = useMemo(
    () => [{ value: ALL, label: "All AI features" }, ...(data?.options.aiFeatures ?? []).map((f) => ({ value: f, label: f }))],
    [data?.options.aiFeatures],
  );
  // keep a filter value visible in its dropdown even if it has no traffic in the current range
  const withCurrent = (opts: { value: string; label: string }[], v?: string) =>
    v && !opts.some((o) => o.value === v) ? [...opts, { value: v, label: v }] : opts;

  const endpoints = useMemo(() => {
    const rows = [...(data?.endpoints ?? [])];
    const errors = (r: EndpointRow) => r.errors4xx + r.errors5xx;
    const by: Record<SortKey, (r: EndpointRow) => number> = {
      count: (r) => r.count,
      errors: errors,
      p95: (r) => r.p95Seconds ?? 0,
      mean: (r) => r.meanSeconds,
    };
    return rows.sort((a, b) => by[sort](b) - by[sort](a));
  }, [data?.endpoints, sort]);

  if (!data && error) return <p className="text-sm text-danger">{error}</p>;
  if (!data) return <LoadingSpinner />;

  const s = data.summary;
  const heapMb = {
    keys: data.heap.keys,
    points: data.heap.points.map((p) => {
      const out: Record<string, number> = { t: p.t };
      for (const k of data.heap.keys) if (p[k] != null) out[k] = p[k] / MB;
      return out as typeof p;
    }),
  };
  const chart = { fromMs: data.fromMs, toMs: data.toMs, stepSeconds: data.stepSeconds };
  const perStep = `per ${stepLabel(data.stepSeconds)}`;
  const kpis = [
    { label: "Requests", value: s.requests.toLocaleString(), sub: `${fmtRate(s.requestsPerSecond)} per second` },
    { label: "5xx share", value: fmtPercent(s.errorRatio5xx), sub: "of the requests above", alert: s.errorRatio5xx > 0.01 },
    { label: "Latency p95", value: fmtOpt(s.latencyP95, fmtSeconds), sub: "HTTP, whole range" },
    { label: "AI calls", value: s.aiCalls.toLocaleString(), sub: `${s.aiErrors} failed · p95 ${fmtOpt(s.aiLatencyP95, fmtSeconds)}`, alert: s.aiErrors > 0 },
    { label: "Heap used", value: fmtOpt(s.heapUsed, fmtMb), sub: `of ${fmtOpt(s.heapMax, fmtMb)} · CPU ${fmtOpt(s.processCpu, fmtPercent)}` },
    { label: "DB connections", value: fmtOpt(s.dbActive, fmtCount), sub: `active of ${fmtOpt(s.dbMax, fmtCount)}` },
    { label: "WebSocket sessions", value: fmtOpt(s.wsSessions, fmtCount), sub: `${fmtOpt(s.threads, fmtCount)} JVM threads` },
  ];

  const sortHeader = (key: SortKey, label: string) => (
    <th className="px-4 py-2.5 text-right font-medium">
      <button
        type="button"
        className={cn("hover:text-foreground", sort === key && "text-foreground")}
        aria-pressed={sort === key}
        onClick={() => setSort(key)}
      >
        {label}
        {sort === key && " ↓"}
      </button>
    </th>
  );

  return (
    <div className="flex flex-col gap-6">
      {/* filters: one row above every chart */}
      <div className="panel flex flex-col gap-3 p-4">
        <div className="flex flex-wrap items-center gap-2">
          <div className="flex flex-wrap gap-1.5" role="group" aria-label="Time range">
            {RANGES.map((r) => (
              <button
                key={r}
                type="button"
                className={cn("chip", range === r && "chip-active")}
                aria-pressed={range === r}
                onClick={() => update({ range: r })}
              >
                {r}
              </button>
            ))}
          </div>
          <span className="mx-1 hidden h-5 w-px bg-border sm:block" />
          <div className="flex flex-wrap gap-1.5" role="group" aria-label="Status">
            <button
              type="button"
              className={cn("chip", !status && "chip-active")}
              aria-pressed={!status}
              onClick={() => update({ status: undefined })}
            >
              All statuses
            </button>
            {STATUSES.map((c) => (
              <button
                key={c}
                type="button"
                className={cn("chip", status === c && "chip-active")}
                aria-pressed={status === c}
                onClick={() => update({ status: status === c ? undefined : c })}
              >
                {c}
              </button>
            ))}
          </div>
          <div className="ml-auto flex items-center gap-2">
            <span className="text-xs text-muted-foreground" aria-live="polite">
              {loading ? "Updating…" : updatedAt ? `Updated ${updatedAt.toLocaleTimeString()}` : ""}
            </span>
            <button type="button" className="icon-btn" aria-label="Refresh now" onClick={load} disabled={loading}>
              <RefreshCw size={15} className={cn(loading && "animate-spin")} />
            </button>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="w-full sm:w-64">
            <Select
              size="sm"
              aria-label="Endpoint"
              value={uri ?? ALL}
              options={withCurrent(endpointOptions, uri)}
              onValueChange={(v) => update({ uri: v === ALL ? undefined : v })}
            />
          </div>
          <div className="w-36">
            <Select
              size="sm"
              aria-label="HTTP method"
              value={method ?? ALL}
              options={withCurrent(methodOptions, method)}
              onValueChange={(v) => update({ method: v === ALL ? undefined : v })}
            />
          </div>
          <div className="w-full sm:w-56">
            <Select
              size="sm"
              aria-label="AI feature"
              value={feature ?? ALL}
              options={withCurrent(featureOptions, feature)}
              onValueChange={(v) => update({ feature: v === ALL ? undefined : v })}
            />
          </div>
          <label className="flex items-center gap-2 text-[13px] text-muted-foreground">
            <input
              type="checkbox"
              className="accent-[var(--brand)]"
              checked={Boolean(includeInternal)}
              onChange={(e) => update({ includeInternal: e.target.checked })}
            />
            Include /actuator
          </label>
          {filtered && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={reset}>
              <X size={14} /> Clear filters
            </button>
          )}
          <div className="ml-auto w-44">
            <Select size="sm" aria-label="Auto-refresh" value={refresh} options={REFRESH_OPTIONS} onValueChange={setRefresh} />
          </div>
        </div>
      </div>

      {error && <p className="text-sm text-danger">{error}</p>}

      <div className="grid grid-cols-2 gap-3 md:grid-cols-4 xl:grid-cols-7">
        {kpis.map((k) => (
          <div key={k.label} className="panel flex flex-col gap-1 p-4">
            <span className="text-xs text-muted-foreground">{k.label}</span>
            <span className={cn("text-[22px] font-bold tracking-tight tabular-nums", k.alert && "text-danger")}>{k.value}</span>
            <span className="text-[11px] text-muted-foreground">{k.sub}</span>
          </div>
        ))}
      </div>

      <h2 className="eyebrow">HTTP</h2>
      <div className="grid gap-4 lg:grid-cols-2">
        <MetricsLineChart
          title="Requests by status"
          caption="requests per second"
          series={data.httpRequests}
          format={fmtRate}
          slotOf={STATUS_SLOT}
          {...chart}
        />
        <MetricsLineChart
          title="Latency"
          caption="seconds, quantiles per step"
          series={data.httpLatency}
          format={fmtSeconds}
          slotOf={QUANTILE_SLOT}
          initiallyHidden={["p99", "mean"]}
          {...chart}
        />
      </div>

      <section className="panel overflow-x-auto">
        <div className="flex items-baseline justify-between gap-3 px-4 pt-4">
          <h3 className="text-[15px] font-semibold">Endpoints</h3>
          <span className="text-xs text-muted-foreground">Click a row to filter the charts by it</span>
        </div>
        <table className="mt-2 w-full min-w-[720px] text-left text-sm tabular-nums">
          <thead className="border-b border-border text-xs text-muted-foreground">
            <tr>
              <th className="px-4 py-2.5 font-medium">Endpoint</th>
              {sortHeader("count", "Requests")}
              {sortHeader("errors", "4xx / 5xx")}
              {sortHeader("mean", "Mean")}
              {sortHeader("p95", "p95")}
            </tr>
          </thead>
          <tbody>
            {endpoints.map((r) => {
              const active = uri === r.uri && method === r.method;
              return (
                <tr
                  key={`${r.method} ${r.uri}`}
                  className={cn("cursor-pointer border-b border-border last:border-0 hover:bg-surface", active && "bg-surface")}
                  onClick={() => update(active ? { uri: undefined, method: undefined } : { uri: r.uri, method: r.method })}
                >
                  <td className="px-4 py-2">
                    <span className="mr-2 inline-block w-14 text-xs font-semibold text-muted-foreground">{r.method}</span>
                    <span className="font-mono text-[13px]">{r.uri}</span>
                  </td>
                  <td className="px-4 py-2 text-right">{r.count.toLocaleString()}</td>
                  <td className={cn("px-4 py-2 text-right", r.errors5xx > 0 && "text-danger")}>
                    {r.errors4xx} / {r.errors5xx}
                  </td>
                  <td className="px-4 py-2 text-right">{fmtSeconds(r.meanSeconds)}</td>
                  <td className="px-4 py-2 text-right">{fmtOpt(r.p95Seconds, fmtSeconds)}</td>
                </tr>
              );
            })}
            {endpoints.length === 0 && (
              <tr>
                <td colSpan={5} className="px-4 py-6 text-center text-muted-foreground">
                  No requests match these filters in this range.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </section>

      <h2 className="eyebrow">AI assistant</h2>
      <div className="grid gap-4 lg:grid-cols-2">
        <MetricsLineChart
          title="AI calls"
          caption="calls per minute by outcome"
          series={data.aiCalls}
          format={fmtRate}
          slotOf={OUTCOME_SLOT}
          labels={{ ok: "Succeeded", error: "Failed" }}
          {...chart}
        />
        <MetricsLineChart
          title="AI latency"
          caption="seconds, quantiles per step"
          series={data.aiLatency}
          format={fmtSeconds}
          slotOf={QUANTILE_SLOT}
          initiallyHidden={["p99", "mean"]}
          {...chart}
        />
      </div>
      {data.aiFeatures.length > 0 && (
        <section className="panel overflow-x-auto">
          <table className="w-full min-w-[560px] text-left text-sm tabular-nums">
            <thead className="border-b border-border text-xs text-muted-foreground">
              <tr>
                <th className="px-4 py-2.5 font-medium">Feature</th>
                <th className="px-4 py-2.5 text-right font-medium">Calls</th>
                <th className="px-4 py-2.5 text-right font-medium">Failed</th>
                <th className="px-4 py-2.5 text-right font-medium">Mean</th>
                <th className="px-4 py-2.5 text-right font-medium">p95</th>
              </tr>
            </thead>
            <tbody>
              {data.aiFeatures.map((f) => (
                <tr
                  key={f.feature}
                  className={cn("cursor-pointer border-b border-border last:border-0 hover:bg-surface", feature === f.feature && "bg-surface")}
                  onClick={() => update({ feature: feature === f.feature ? undefined : f.feature })}
                >
                  <td className="px-4 py-2 font-mono text-[13px]">{f.feature}</td>
                  <td className="px-4 py-2 text-right">{f.count.toLocaleString()}</td>
                  <td className={cn("px-4 py-2 text-right", f.errors > 0 && "text-danger")}>{f.errors}</td>
                  <td className="px-4 py-2 text-right">{fmtSeconds(f.meanSeconds)}</td>
                  <td className="px-4 py-2 text-right">{fmtOpt(f.p95Seconds, fmtSeconds)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      <h2 className="eyebrow">Security and moderation</h2>
      <div className="grid gap-4 lg:grid-cols-3">
        <MetricsLineChart title="Logins" integer caption={`attempts ${perStep}, by outcome`} series={data.logins} format={fmtCount} slotOf={LOGIN_SLOT} {...chart} />
        <MetricsLineChart title="Rate-limited (429)" integer caption={`requests ${perStep}, by scope`} series={data.rateLimited} format={fmtCount} slotOf={fixedSlots([])} {...chart} />
        <MetricsLineChart title="Moderation verdicts" integer caption={`stories ${perStep}`} series={data.moderationVerdicts} format={fmtCount} slotOf={fixedSlots([])} {...chart} />
      </div>

      <h2 className="eyebrow">Server</h2>
      <div className="grid gap-4 lg:grid-cols-2">
        <MetricsLineChart
          title="Heap memory"
          caption="average per step"
          series={heapMb}
          format={fmtMbValue}
          slotOf={(k) => PAIR_SLOT(k === "heapUsed" ? "used" : "max")}
          labels={{ heapUsed: "Used", heapMax: "Max" }}
          {...chart}
        />
        <MetricsLineChart
          title="CPU"
          caption="share of the CPUs, average per step"
          series={data.cpu}
          format={fmtPercent}
          labels={{ processCpu: "This app", systemCpu: "Whole host" }}
          {...chart}
        />
        <MetricsLineChart
          title="Database connections"
          caption="HikariCP pool, average per step"
          series={data.dbConnections}
          format={fmtCount}
          slotOf={(k) => PAIR_SLOT(k === "dbActive" ? "used" : "max")}
          labels={{ dbActive: "Active", dbMax: "Pool size" }}
          integer
          {...chart}
        />
        <MetricsLineChart title="WebSocket sessions" integer caption="open STOMP sessions, average per step" series={data.wsSessions} format={fmtCount} labels={{ wsSessions: "Sessions" }} {...chart} />
      </div>

      <section className="panel flex flex-wrap items-center justify-between gap-3 p-5">
        <p className="max-w-[720px] text-[13px] text-muted-foreground">
          Sampled by the server every {data.sampleSeconds} s since{" "}
          {data.collectingSinceMs ? new Date(data.collectingSinceMs).toLocaleString() : "the next sample"}, kept for 24 hours and
          lost on restart; each chart point covers {stepLabel(data.stepSeconds)}. Grafana keeps the long history.
        </p>
        {grafanaUrl && (
          <a href={grafanaUrl} target="_blank" rel="noreferrer" className="btn btn-outline btn-sm">
            Open Grafana <ExternalLink size={14} />
          </a>
        )}
      </section>
    </div>
  );
}
