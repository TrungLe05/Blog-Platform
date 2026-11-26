import { useEffect, useMemo, useRef } from "react";
import hljs from "highlight.js/lib/common";
import { sanitizeHtml } from "@/shared/lib/sanitizeHtml";
import { cn } from "@/shared/lib/utils";

hljs.configure({ ignoreUnescapedHTML: true });

/**
 * Published story HTML: sanitized, styled by .prose-content, with code blocks syntax-highlighted.
 * Blocks written in the editor carry `language-<name>`; older ones without it are auto-detected.
 */
export default function RichContent({ html, className }: { html: string | null | undefined; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);
  const clean = useMemo(() => sanitizeHtml(html), [html]);

  useEffect(() => {
    ref.current?.querySelectorAll<HTMLElement>("pre code").forEach((el) => {
      if (el.classList.contains("language-plaintext")) return;
      hljs.highlightElement(el);
    });
  }, [clean]);

  return <div ref={ref} className={cn("prose-content", className)} dangerouslySetInnerHTML={{ __html: clean }} />;
}
