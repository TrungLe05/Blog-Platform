import { useTheme } from "@/shared/hooks/useTheme";

type Theme = "light" | "dark" | "system";

const THEMES: { key: Theme; label: string; swatch: string }[] = [
  { key: "light", label: "Light", swatch: "bg-white" },
  { key: "dark", label: "Dark", swatch: "bg-[#121212]" },
  { key: "system", label: "System", swatch: "bg-[linear-gradient(90deg,#ffffff_50%,#121212_50%)]" },
];

export default function AppearanceSection() {
  const { theme, changeTheme } = useTheme();
  return (
    <div className="flex max-w-[520px] flex-col gap-3">
      <p className="text-sm text-muted-foreground">Saved on this device.</p>
      <div role="radiogroup" aria-label="Theme" className="grid grid-cols-3 gap-3">
        {THEMES.map((t) => {
          const active = theme === t.key;
          return (
            <button
              key={t.key}
              type="button"
              role="radio"
              aria-checked={active}
              onClick={() => changeTheme(t.key)}
              className="flex flex-col gap-2 text-left text-[13px] font-medium"
            >
              <span
                className={`h-[72px] rounded-lg ${t.swatch} ${
                  active ? "border-2 border-brand" : "border border-border"
                }`}
              />
              <span className="flex items-center gap-2">
                <span
                  className={`flex size-4 items-center justify-center rounded-full border ${
                    active ? "border-brand" : "border-subtle-foreground"
                  }`}
                >
                  {active && <span className="size-2 rounded-full bg-brand" />}
                </span>
                {t.label}
              </span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
