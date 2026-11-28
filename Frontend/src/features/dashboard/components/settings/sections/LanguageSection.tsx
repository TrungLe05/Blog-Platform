import { useState } from "react";
import { toast } from "sonner";
import { Select } from "@/shared/components/ui/select";

type Language = "en" | "vi";

const LANGUAGES: { value: Language; label: string }[] = [
  { value: "en", label: "English" },
  { value: "vi", label: "Tiếng Việt" },
];

export default function LanguageSection() {
  const [selected, setSelected] = useState<Language>("en");
  return (
    <div className="field max-w-[520px]">
      <span>Language</span>
      <Select
        aria-label="Language"
        value={selected}
        options={LANGUAGES}
        onValueChange={(code) => {
          setSelected(code);
          toast.success(`Language set to ${LANGUAGES.find((l) => l.value === code)?.label}`);
        }}
      />
    </div>
  );
}
