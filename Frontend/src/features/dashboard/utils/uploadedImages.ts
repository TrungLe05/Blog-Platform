/**
 * Pasted images travel as base64 `data:` URLs until a save uploads them; the server answers with
 * the same HTML where each of those `src`s is an S3 URL. Pairing the two lets the editor swap the
 * URLs in, so the next save does not upload the same image again (audit 28/11 M-3).
 */
function imageSrcs(html: string): string[] {
  const doc = new DOMParser().parseFromString(html, "text/html");
  return Array.from(doc.querySelectorAll("img")).map((img) => img.getAttribute("src") ?? "");
}

/** data URL → uploaded URL; empty when the two documents' images do not line up one to one. */
export function uploadedImageMap(sentHtml: string, savedHtml: string | null | undefined): Map<string, string> {
  const map = new Map<string, string>();
  if (!savedHtml || !sentHtml.includes("data:image/")) return map;
  const sent = imageSrcs(sentHtml);
  const saved = imageSrcs(savedHtml);
  if (sent.length !== saved.length) return map;
  sent.forEach((src, i) => {
    const url = saved[i];
    if (src.startsWith("data:image/") && url && !url.startsWith("data:")) map.set(src, url);
  });
  return map;
}

export function replaceImageSrcs(html: string, map: Map<string, string>): string {
  let out = html;
  map.forEach((url, dataUrl) => {
    out = out.split(dataUrl).join(url);
  });
  return out;
}
