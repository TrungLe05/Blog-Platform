import DOMPurify from "dompurify";

/** Only YouTube embed players may be framed (the editor's video embed writes youtube-nocookie URLs). */
const YOUTUBE_EMBED = /^https:\/\/(www\.)?(youtube\.com|youtube-nocookie\.com)\/embed\/[\w-]{6,20}(\?[\w=&%.-]*)?$/;

DOMPurify.addHook("afterSanitizeAttributes", (node) => {
  // Links in user content open in a new tab without giving the target page access to window.opener
  if (node.tagName === "A" && node.getAttribute("target") === "_blank") {
    node.setAttribute("rel", "noopener noreferrer nofollow");
  }
  if (node.tagName === "IFRAME") {
    if (!YOUTUBE_EMBED.test(node.getAttribute("src") ?? "")) {
      node.parentNode?.removeChild(node);
      return;
    }
    node.setAttribute("allowfullscreen", "true");
    node.setAttribute("loading", "lazy");
    node.setAttribute("referrerpolicy", "strict-origin-when-cross-origin");
  }
});

/**
 * Sanitize user-authored HTML (blog content) before passing it to dangerouslySetInnerHTML.
 * The backend also sanitizes on save (BlogHtmlSanitizer); this covers content stored
 * before that existed and anything rendered straight from the editor (preview).
 */
export function sanitizeHtml(html: string | null | undefined): string {
  if (!html) return "";
  return DOMPurify.sanitize(html, {
    USE_PROFILES: { html: true },
    ADD_TAGS: ["iframe"],
    ADD_ATTR: ["target", "allowfullscreen", "frameborder", "data-youtube-video", "loading", "referrerpolicy"],
    FORBID_TAGS: ["style", "form", "input", "button", "textarea", "select"],
  });
}
