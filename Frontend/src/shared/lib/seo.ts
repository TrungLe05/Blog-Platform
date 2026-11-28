import { useEffect } from "react";

/**
 * Per-page title, description, canonical URL, Open Graph / Twitter tags and JSON-LD (docs/seo.md).
 * Google renders the SPA and reads these after the page's JavaScript runs.
 *
 * Tags are updated in place (one of each), never appended, so navigating between pages never
 * leaves stale or duplicate tags, and the static <title> in index.html is replaced rather than
 * shadowing the page's own title.
 */
export interface SeoOptions {
  /** Page title without the site name; omit for the home page. */
  title?: string;
  /** 50–160 characters works best in search results. */
  description?: string;
  /** Path of the canonical URL, e.g. `/blog/123`; defaults to the current path without query. */
  path?: string;
  /** Absolute image URL for link previews (a story's cover). */
  image?: string | null;
  type?: "website" | "article";
  /** Private or thin pages (dashboard, login, 404): keep them out of search results. */
  noindex?: boolean;
  /** schema.org data, e.g. a BlogPosting for a story. */
  jsonLd?: Record<string, unknown> | null;
}

export const SITE_NAME = "Codequill";
export const DEFAULT_DESCRIPTION =
  "Codequill: where engineers write. A blog for developers, with an AI-assisted editor.";

/** Absolute URL on this site (the SPA and the API share one origin in production). */
export function absoluteUrl(path: string) {
  return new URL(path, window.location.origin).toString();
}

function setMeta(attr: "name" | "property", key: string, content: string | null | undefined) {
  let el = document.head.querySelector<HTMLMetaElement>(`meta[${attr}="${key}"]`);
  if (!content) {
    el?.remove();
    return;
  }
  if (!el) {
    el = document.createElement("meta");
    el.setAttribute(attr, key);
    document.head.appendChild(el);
  }
  el.setAttribute("content", content);
}

function setCanonical(href: string | null) {
  let el = document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
  if (!href) {
    el?.remove();
    return;
  }
  if (!el) {
    el = document.createElement("link");
    el.rel = "canonical";
    document.head.appendChild(el);
  }
  el.href = href;
}

function setJsonLd(data: Record<string, unknown> | null | undefined) {
  let el = document.head.querySelector<HTMLScriptElement>('script[type="application/ld+json"][data-seo]');
  if (!data) {
    el?.remove();
    return;
  }
  if (!el) {
    el = document.createElement("script");
    el.type = "application/ld+json";
    el.dataset.seo = "";
    document.head.appendChild(el);
  }
  // "<" escaped so text inside the data can never close the script tag
  el.textContent = JSON.stringify(data).replace(/</g, "\\u003c");
}

export function useSeo(options: SeoOptions) {
  const { title, description, path, image, type = "website", noindex = false, jsonLd } = options;
  const jsonLdKey = jsonLd ? JSON.stringify(jsonLd) : "";

  useEffect(() => {
    const fullTitle = title ? `${title} · ${SITE_NAME}` : `${SITE_NAME}: where engineers write`;
    const desc = description?.trim() || DEFAULT_DESCRIPTION;
    const url = noindex ? null : absoluteUrl(path ?? window.location.pathname);

    document.title = fullTitle;
    setMeta("name", "description", desc);
    setMeta("name", "robots", noindex ? "noindex, nofollow" : "index, follow");
    setCanonical(url);

    setMeta("property", "og:site_name", SITE_NAME);
    setMeta("property", "og:title", fullTitle);
    setMeta("property", "og:description", desc);
    setMeta("property", "og:type", type);
    setMeta("property", "og:url", url);
    setMeta("property", "og:image", image ?? null);
    setMeta("name", "twitter:card", image ? "summary_large_image" : "summary");
    setMeta("name", "twitter:title", fullTitle);
    setMeta("name", "twitter:description", desc);
    setMeta("name", "twitter:image", image ?? null);

    setJsonLd(noindex ? null : jsonLd);
    // jsonLd is compared by content (jsonLdKey), not by object identity
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [title, description, path, image, type, noindex, jsonLdKey]);
}

/** Search-result snippet from a story's summary or text: plain text, about 155 characters. */
export function snippet(text: string | null | undefined, max = 155) {
  const plain = (text ?? "").replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim();
  if (plain.length <= max) return plain;
  const cut = plain.slice(0, max);
  return `${cut.slice(0, cut.lastIndexOf(" ") > 80 ? cut.lastIndexOf(" ") : max).trimEnd()}…`;
}
