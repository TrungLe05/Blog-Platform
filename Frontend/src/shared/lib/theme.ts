export type Theme = "light" | "dark" | "system";

export const THEME_STORAGE_KEY = "blogai-theme";

export function getSavedTheme(): Theme {
  return (localStorage.getItem(THEME_STORAGE_KEY) as Theme | null) ?? "system";
}

export function applyTheme(theme: Theme) {
  const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
  document.documentElement.classList.toggle(
    "dark",
    theme === "dark" || (theme === "system" && prefersDark),
  );
}

/** Apply the saved theme before the first render (called from main.tsx). */
export function initTheme() {
  applyTheme(getSavedTheme());
}
