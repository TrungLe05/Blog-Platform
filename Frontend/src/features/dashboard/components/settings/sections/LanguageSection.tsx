import { useState } from "react";
import { toast } from "sonner";

type Language = "en" | "vi";

const LANGUAGES: { code: Language; label: string }[] = [
  { code: "en", label: "English" },
  { code: "vi", label: "Tiếng Việt" },
];

export default function LanguageSection() {
  const [selected, setSelected] = useState<Language>("en");
  return (
    <label className="field max-w-[520px]">
      Language
      <select
        className="input"
        value={selected}
        onChange={(e) => {
          const code = e.target.value as Language;
          setSelected(code);
          toast.success(`Language set to ${LANGUAGES.find((l) => l.code === code)?.label}`);
        }}
      >
        {LANGUAGES.map((lang) => (
          <option key={lang.code} value={lang.code}>
            {lang.label}
          </option>
        ))}
      </select>
    </label>
  );
}
