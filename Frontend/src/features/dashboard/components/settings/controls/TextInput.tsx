export default function TextInput({
  type = "text",
  placeholder,
  value,
  onChange,
  suffix,
  label,
  autoComplete,
}: {
  type?: string;
  placeholder?: string;
  value: string;
  onChange: (v: string) => void;
  /** Trailing control inside the field, e.g. a show/hide password button */
  suffix?: React.ReactNode;
  /** Accessible name when there is no visible <label> around the field */
  label?: string;
  autoComplete?: string;
}) {
  return (
    <div className="relative">
      <input
        type={type}
        placeholder={placeholder}
        aria-label={label ?? placeholder}
        autoComplete={autoComplete}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className={`input ${suffix ? "pr-11" : ""}`}
      />
      {suffix && (
        <div className="absolute right-2 top-1/2 flex -translate-y-1/2 text-muted-foreground">{suffix}</div>
      )}
    </div>
  );
}
