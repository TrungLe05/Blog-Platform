import { useLayoutEffect, useMemo, useRef, useState } from "react";
import { MetricsSeries } from "@/features/admin/types/admin.types";
import { vizColor } from "@/features/admin/utils/vizColor";
import { cn } from "@/shared/lib/utils";

const HEIGHT = 200;
const PAD = { top: 12, right: 12, bottom: 24, left: 52 };

interface Props {
  title: string;
  /** Short unit / meaning line under the title, e.g. "requests per second". */
  caption?: string;
  series: MetricsSeries;
  fromMs: number;
  toMs: number;
  stepSeconds: number;
  format: (v: number) => string;
  /** Display name per key; defaults to the key. */
  labels?: Record<string, string>;
  /** Colour slot per key; defaults to the key's position in `series.keys`. */
  slotOf?: (key: string, index: number) => number;
  /** Values are counts: ticks on whole numbers. */
  integer?: boolean;
  /** Keys hidden until the reader turns them on in the legend. */
  initiallyHidden?: string[];
  className?: string;
}

/** A 1/2/2.5/5 × 10ⁿ tick step that splits `max` into about four bands; whole numbers for counts. */
function yScale(max: number, integer: boolean) {
  const raw = Math.max(max, integer ? 1 : 1e-9) / 4;
  const exp = Math.pow(10, Math.floor(Math.log10(raw)));
  const f = raw / exp;
  let step = (f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10) * exp;
  if (integer) step = Math.max(1, Math.ceil(step));
  const top = Math.max(step, Math.ceil(max / step - 1e-9) * step);
  const ticks: number[] = [];
  for (let v = 0; v <= top + step / 2; v += step) ticks.push(v);
  return { top, ticks };
}

const timeFmt = (ms: number) => new Date(ms).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });

/**
 * A small time-series line chart for the admin Metrics tab, drawn in SVG with the theme tokens:
 * 2px lines broken where there is no data, recessive grid, crosshair + tooltip on hover, a legend that
 * toggles series, and a table view of the same numbers.
 */
export function MetricsLineChart({
  title,
  caption,
  series,
  fromMs,
  toMs,
  stepSeconds,
  format,
  labels = {},
  slotOf = (_k, i) => i,
  integer = false,
  initiallyHidden = [],
  className,
}: Props) {
  const wrapRef = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(480);
  const [hidden, setHidden] = useState<Set<string>>(() => new Set(initiallyHidden));
  const [hover, setHover] = useState<number | null>(null);
  const [asTable, setAsTable] = useState(false);

  useLayoutEffect(() => {
    const el = wrapRef.current;
    if (!el) return;
    const ro = new ResizeObserver(([entry]) => setWidth(Math.max(240, entry.contentRect.width)));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const keys = series.keys;
  const visible = keys.filter((k) => !hidden.has(k));
  const points = series.points;
  const label = (k: string) => labels[k] ?? k;
  const slot = (k: string) => slotOf(k, keys.indexOf(k));

  const plotW = width - PAD.left - PAD.right;
  const plotH = HEIGHT - PAD.top - PAD.bottom;
  const span = Math.max(1, toMs - fromMs);
  const x = (t: number) => PAD.left + ((t - fromMs) / span) * plotW;

  const { top: yMax, ticks: yTicks } = useMemo(() => {
    let m = 0;
    for (const p of points) for (const k of visible) if (p[k] != null && p[k] > m) m = p[k];
    return yScale(m, integer);
  }, [points, visible, integer]);
  const y = (v: number) => PAD.top + plotH - (v / yMax) * plotH;

  // one path per series, broken where a step has no value or samples are missing (e.g. a restart)
  const paths = useMemo(() => {
    const gap = stepSeconds * 1000 * 1.5;
    return visible.map((k) => {
      let d = "";
      const lone: { t: number; v: number }[] = [];
      let prevT: number | null = null;
      let runLen = 0;
      let runStart: { t: number; v: number } | null = null;
      for (const p of points) {
        const v = p[k];
        if (v == null || (prevT != null && p.t - prevT > gap)) {
          if (runLen === 1 && runStart) lone.push(runStart);
          runLen = 0;
          if (v == null) {
            prevT = null;
            continue;
          }
        }
        d += `${runLen === 0 ? "M" : "L"}${x(p.t).toFixed(1)},${y(v).toFixed(1)}`;
        if (runLen === 0) runStart = { t: p.t, v };
        runLen++;
        prevT = p.t;
      }
      if (runLen === 1 && runStart) lone.push(runStart);
      return { k, d, lone };
    });
    // x and y only change with these inputs
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [points, visible.join("|"), width, yMax, fromMs, toMs, stepSeconds]);

  const xTicks = Array.from({ length: 5 }, (_, i) => fromMs + (span * i) / 4);

  const onMove = (e: React.PointerEvent<SVGRectElement>) => {
    if (points.length === 0) return;
    const rect = e.currentTarget.getBoundingClientRect();
    const t = fromMs + ((e.clientX - rect.left) / rect.width) * span;
    let best = 0;
    for (let i = 1; i < points.length; i++) if (Math.abs(points[i].t - t) < Math.abs(points[best].t - t)) best = i;
    setHover(best);
  };

  const hp = hover != null ? points[hover] : null;
  const toggle = (k: string) =>
    setHidden((h) => {
      const next = new Set(h);
      if (next.has(k)) next.delete(k);
      else next.add(k);
      return next;
    });

  return (
    <section className={cn("panel flex min-w-0 flex-col gap-3 p-5", className)}>
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 flex-col gap-0.5">
          <h3 className="text-[15px] font-semibold">{title}</h3>
          {caption && <span className="text-xs text-muted-foreground">{caption}</span>}
        </div>
        <button
          type="button"
          className="btn btn-ghost btn-sm shrink-0"
          aria-pressed={asTable}
          onClick={() => setAsTable((v) => !v)}
        >
          {asTable ? "Chart" : "Table"}
        </button>
      </div>

      {keys.length > 1 && (
        <div className="flex flex-wrap gap-x-3 gap-y-1" aria-label={`${title} series`}>
          {keys.map((k) => (
            <button
              key={k}
              type="button"
              aria-pressed={!hidden.has(k)}
              onClick={() => toggle(k)}
              className={cn(
                "flex items-center gap-1.5 rounded px-1 text-xs text-muted-foreground hover:text-foreground",
                hidden.has(k) && "opacity-45",
              )}
              title={hidden.has(k) ? `Show ${label(k)}` : `Hide ${label(k)}`}
            >
              <span className="h-0.5 w-3.5 rounded-full" style={{ background: vizColor(slot(k)) }} />
              {label(k)}
            </button>
          ))}
        </div>
      )}

      <div ref={wrapRef} className="relative">
        {asTable ? (
          <div className="max-h-[200px] overflow-auto">
            <table className="w-full text-left text-xs tabular-nums">
              <thead className="sticky top-0 bg-background text-muted-foreground">
                <tr>
                  <th className="py-1 pr-3 font-medium">Time</th>
                  {keys.map((k) => (
                    <th key={k} className="py-1 pr-3 text-right font-medium">
                      {label(k)}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {[...points].reverse().map((p) => (
                  <tr key={p.t} className="border-t border-border">
                    <td className="py-1 pr-3 text-muted-foreground">{new Date(p.t).toLocaleTimeString()}</td>
                    {keys.map((k) => (
                      <td key={k} className="py-1 pr-3 text-right">
                        {p[k] == null ? "–" : format(p[k])}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
            {points.length === 0 && <p className="py-6 text-center text-xs text-muted-foreground">No data in this range.</p>}
          </div>
        ) : (
          <>
            <svg
              width={width}
              height={HEIGHT}
              role="img"
              aria-label={`${title}${caption ? `, ${caption}` : ""}. Use the Table button for the numbers.`}
              className="block select-none"
            >
              {yTicks.map((v) => (
                <g key={v}>
                  <line x1={PAD.left} x2={width - PAD.right} y1={y(v)} y2={y(v)} style={{ stroke: "var(--border)" }} />
                  <text
                    x={PAD.left - 8}
                    y={y(v)}
                    textAnchor="end"
                    dominantBaseline="middle"
                    className="text-[10px]"
                    style={{ fill: "var(--muted-foreground)" }}
                  >
                    {format(v)}
                  </text>
                </g>
              ))}
              {xTicks.map((t, i) => (
                <text
                  key={t}
                  x={x(t)}
                  y={HEIGHT - 6}
                  textAnchor={i === 0 ? "start" : i === xTicks.length - 1 ? "end" : "middle"}
                  className="text-[10px]"
                  style={{ fill: "var(--muted-foreground)" }}
                >
                  {timeFmt(t)}
                </text>
              ))}

              {paths.map(({ k, d, lone }) => (
                <g key={k}>
                  <path
                    d={d}
                    fill="none"
                    strokeWidth={2}
                    strokeLinejoin="round"
                    strokeLinecap="round"
                    style={{ stroke: vizColor(slot(k)) }}
                  />
                  {lone.map((p) => (
                    <circle key={p.t} cx={x(p.t)} cy={y(p.v)} r={4} style={{ fill: vizColor(slot(k)) }} />
                  ))}
                </g>
              ))}

              {hp && (
                <g pointerEvents="none">
                  <line
                    x1={x(hp.t)}
                    x2={x(hp.t)}
                    y1={PAD.top}
                    y2={PAD.top + plotH}
                    style={{ stroke: "var(--muted-foreground)" }}
                    strokeDasharray="3 3"
                  />
                  {visible.map((k) =>
                    hp[k] == null ? null : (
                      <circle
                        key={k}
                        cx={x(hp.t)}
                        cy={y(hp[k])}
                        r={4}
                        strokeWidth={2}
                        style={{ fill: vizColor(slot(k)), stroke: "var(--background)" }}
                      />
                    ),
                  )}
                </g>
              )}

              <rect
                x={PAD.left}
                y={PAD.top}
                width={plotW}
                height={plotH}
                fill="transparent"
                onPointerMove={onMove}
                onPointerLeave={() => setHover(null)}
              />
            </svg>

            {points.length === 0 && (
              <p className="pointer-events-none absolute inset-0 flex items-center justify-center text-xs text-muted-foreground">
                No data in this range yet.
              </p>
            )}

            {hp && (
              <div
                className="pointer-events-none absolute top-1 z-10 min-w-[150px] rounded-lg border border-border bg-background px-3 py-2 text-xs shadow-md"
                style={x(hp.t) > width / 2 ? { right: width - x(hp.t) + 12 } : { left: x(hp.t) + 12 }}
              >
                <div className="mb-1 text-muted-foreground">{new Date(hp.t).toLocaleString()}</div>
                {visible.map((k) => (
                  <div key={k} className="flex items-center justify-between gap-4">
                    <span className="flex items-center gap-1.5">
                      <span className="h-2 w-2 rounded-full" style={{ background: vizColor(slot(k)) }} />
                      {label(k)}
                    </span>
                    <span className="font-medium tabular-nums">{hp[k] == null ? "–" : format(hp[k])}</span>
                  </div>
                ))}
              </div>
            )}
          </>
        )}
      </div>
    </section>
  );
}
