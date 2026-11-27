import { Link } from "react-router-dom";
import { cn } from "@/shared/lib/utils";

/**
 * Codequill mark: a drop of ink falling onto a stack of layers (writing × tech stack).
 * The colours are fixed brand colours, except the tile, which follows the theme.
 * Keep in sync with public/favicon.svg.
 */
export function LogoMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 48 48" aria-hidden="true" className={cn("size-[1.15em] shrink-0", className)}>
      <rect width="48" height="48" rx="12" className="fill-[var(--logo-tile)]" />
      <path
        d="M11 27l13 6.5L37 27M11 33l13 6.5L37 33"
        fill="none"
        stroke="#ffffff"
        strokeWidth="3.4"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M24 7c4.5 5.5 7 9 7 12.5a7 7 0 0 1-14 0C17 16 19.5 12.5 24 7z" fill="#3FB37A" />
    </svg>
  );
}

/** Mark + "codequill" wordmark: monospace "code", serif "quill" in the brand colour. Size it with a text-* class. */
export default function Logo({ className, to = "/" }: { className?: string; to?: string }) {
  return (
    <Link
      to={to}
      aria-label="Codequill home"
      className={cn("flex shrink-0 select-none items-center gap-[0.35em] text-[24px] text-foreground", className)}
    >
      <LogoMark />
      <span className="leading-none">
        <span className="font-mono font-bold tracking-[-0.05em]">code</span>
        <span className="font-serif font-bold tracking-tight text-brand">quill</span>
      </span>
    </Link>
  );
}
