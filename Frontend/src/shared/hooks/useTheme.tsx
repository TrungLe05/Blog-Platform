import { useEffect, useState } from "react";
import {
  applyTheme,
  getSavedTheme,
  saveTheme,
  type Theme,
} from "@/shared/lib/theme";

export type { Theme };

export function useTheme() {
  const [theme, setTheme] = useState<Theme>(getSavedTheme);

  // Follow OS changes while in "system" mode
  useEffect(() => {
    const mediaQuery = window.matchMedia("(prefers-color-scheme: dark)");
    const handleChange = () => {
      if (theme === "system") applyTheme("system");
    };
    mediaQuery.addEventListener("change", handleChange);
    return () => mediaQuery.removeEventListener("change", handleChange);
  }, [theme]);

  const changeTheme = (next: Theme) => {
    saveTheme(next);
    setTheme(next);
    applyTheme(next);
  };

  return { theme, changeTheme };
}
