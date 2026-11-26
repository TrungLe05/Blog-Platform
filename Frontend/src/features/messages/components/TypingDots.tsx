export default function TypingDots() {
  return (
    <span className="flex items-end gap-1 rounded-2xl border border-border bg-background px-3.5 py-3" aria-label="Typing">
      {[0, 1, 2].map((i) => (
        <span
          key={i}
          className="block size-1.5 rounded-full bg-subtle-foreground"
          style={{ animation: "typingBounce 1.2s ease-in-out infinite", animationDelay: `${i * 0.2}s` }}
        />
      ))}
    </span>
  );
}
