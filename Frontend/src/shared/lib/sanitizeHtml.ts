import DOMPurify from "dompurify";

// Links in user content open in a new tab without giving the target page access to window.opener
DOMPurify.addHook("afterSanitizeAttributes", (node) => {
  if (node.tagName === "A" && node.getAttribute("target") === "_blank") {
    node.setAttribute("rel", "noopener noreferrer nofollow");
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
    ADD_ATTR: ["target"],
    FORBID_TAGS: ["style", "form", "input", "button", "textarea", "select"],
  });
}
