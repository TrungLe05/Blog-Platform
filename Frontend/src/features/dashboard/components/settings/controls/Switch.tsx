export default function Switch({
  enabled,
  onChange,
  label,
}: {
  enabled: boolean;
  onChange: (v: boolean) => void;
  /** Accessible name; pass it when the visible text is not a <label> for this switch */
  label?: string;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={enabled}
      aria-label={label}
      onClick={() => onChange(!enabled)}
      className={`relative h-[26px] w-11 shrink-0 rounded-full transition-colors ${
        enabled ? "bg-brand" : "bg-surface-strong"
      }`}
    >
      <span
        className={`absolute top-[3px] size-5 rounded-full bg-white shadow-sm transition-[left] ${
          enabled ? "left-[21px]" : "left-[3px]"
        }`}
      />
    </button>
  );
}
