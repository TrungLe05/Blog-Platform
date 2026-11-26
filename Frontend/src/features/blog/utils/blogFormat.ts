/** Shared display helpers for blog lists and the article page. */

const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

/**
 * The API sends dates as "dd/MM/yyyy" (sometimes with a time after it).
 * Returns e.g. "Nov 24" for this year and "Nov 24, 2025" otherwise; anything unparseable is returned as is.
 */
export function formatBlogDate(value?: string) {
  if (!value) return "";
  const m = value.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})/);
  if (!m) return value;
  const [, d, mo, y] = m;
  const label = `${MONTHS[Number(mo) - 1] ?? mo} ${Number(d)}`;
  return Number(y) === new Date().getFullYear() ? label : `${label}, ${y}`;
}

/** 1234 → "1.2K" */
export function formatCount(n?: number) {
  if (!n) return "0";
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(1).replace(/\.0$/, "")}M`;
  if (n >= 1_000) return `${(n / 1_000).toFixed(1).replace(/\.0$/, "")}K`;
  return String(n);
}

/** Rough reading time from the HTML body, 220 words per minute. */
export function readingTime(html?: string) {
  if (!html) return 1;
  const words = html.replace(/<[^>]+>/g, " ").trim().split(/\s+/).filter(Boolean).length;
  return Math.max(1, Math.round(words / 220));
}
