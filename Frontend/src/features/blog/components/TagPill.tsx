interface Props {
  tag: string;
  onClick?: (e: React.MouseEvent) => void;
  size?: "sm" | "md";
}

/** Topic tag. Renders a button when clickable so it is reachable by keyboard. */
export default function TagPill({ tag, onClick, size = "sm" }: Props) {
  const sizing = size === "md" ? "px-3.5 py-2 text-sm" : "px-2.5 py-1 text-xs";
  const base = `inline-flex items-center rounded-full bg-surface text-foreground ${sizing}`;

  if (onClick) {
    return (
      <button type="button" onClick={onClick} className={`${base} transition-colors hover:bg-surface-strong`}>
        {tag}
      </button>
    );
  }
  return <span className={base}>{tag}</span>;
}
