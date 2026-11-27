import { cn } from "@/shared/lib/utils";

interface AvatarProps {
  src?: string | null;
  name?: string | null;
  /** Tailwind size classes, e.g. "size-8" */
  className?: string;
  /** Font size for the initials fallback, e.g. "text-lg" on a large avatar */
  textClassName?: string;
}

function getInitials(name?: string | null) {
  if (!name) return "?";
  return (
    name
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((w) => w[0])
      .join("")
      .toUpperCase() || "?"
  );
}

/** Round avatar: the photo when there is one, otherwise initials on the brand tint. */
export default function Avatar({ src, name, className, textClassName }: AvatarProps) {
  return (
    <span
      className={cn(
        "inline-flex size-8 shrink-0 items-center justify-center overflow-hidden rounded-full bg-brand-soft text-brand",
        className,
      )}
      title={name ?? undefined}
    >
      {src ? (
        <img src={src} alt={name ?? ""} className="size-full object-cover" />
      ) : (
        <span className={cn("select-none text-[11px] font-semibold leading-none", textClassName)}>
          {getInitials(name)}
        </span>
      )}
    </span>
  );
}
