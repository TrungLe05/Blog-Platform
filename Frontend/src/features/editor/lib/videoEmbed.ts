/**
 * Turns what a writer pastes for a video into something the TipTap Youtube extension accepts:
 * a plain link (watch?v=, youtu.be, shorts, embed) or YouTube's "Embed" code (<iframe … src="…">).
 * The start time (?start=60 or ?t=1m30s) is kept, because the extension drops query strings.
 */
export function parseVideoInput(input: string): { src: string; start?: number } | null {
  let raw = input.trim();
  if (!raw) return null;

  if (/<iframe/i.test(raw)) {
    // Parsed as an inert document: nothing in it runs or loads.
    const frame = new DOMParser().parseFromString(raw, "text/html").querySelector("iframe");
    raw = frame?.getAttribute("src")?.trim() ?? "";
    if (!raw) return null;
  }

  // youtube.com/shorts/ID is not understood by the extension; it plays fine as a normal video.
  raw = raw.replace(/youtube\.com\/shorts\/([\w-]+)/i, "youtube.com/watch?v=$1");

  let start: number | undefined;
  try {
    const url = new URL(raw.startsWith("http") ? raw : `https://${raw}`);
    start = parseSeconds(url.searchParams.get("start") ?? url.searchParams.get("t"));
  } catch {
    return null;
  }
  return { src: raw, start };
}

/** "90", "90s", "1m30s", "1h2m3s" → seconds. */
function parseSeconds(value: string | null): number | undefined {
  if (!value) return undefined;
  if (/^\d+s?$/.test(value)) return Number.parseInt(value, 10) || undefined;
  const m = value.match(/^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/);
  if (!m) return undefined;
  const total = Number(m[1] ?? 0) * 3600 + Number(m[2] ?? 0) * 60 + Number(m[3] ?? 0);
  return total || undefined;
}

/** Video id from any YouTube URL form, for the thumbnail preview; null when there is none. */
export function youtubeId(src: string): string | null {
  const m = src.match(/(?:[?&]v=|youtu\.be\/|\/embed\/|\/shorts\/|\/v\/)([\w-]{6,20})/);
  return m?.[1] ?? null;
}

/** 75 → "1:15" */
export const formatStart = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;

/** True when pasted text is YouTube's embed code rather than prose. */
export const isYoutubeEmbedCode = (text: string) =>
  /^\s*<iframe[^>]+src=["'][^"']*(youtube\.com|youtube-nocookie\.com)\/embed\//i.test(text);
