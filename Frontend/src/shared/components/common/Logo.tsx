import { Link } from "react-router-dom";
import { cn } from "@/shared/lib/utils";

/** "BlogAI" wordmark in the serif face, "AI" in the brand colour. */
export default function Logo({ className, to = "/" }: { className?: string; to?: string }) {
  return (
    <Link
      to={to}
      className={cn("shrink-0 select-none font-serif text-[26px] font-bold tracking-tight text-foreground", className)}
    >
      Blog<span className="text-brand">AI</span>
    </Link>
  );
}
