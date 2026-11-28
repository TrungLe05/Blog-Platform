export type Theme = "light" | "dark" | "system";

/** Guests (and the fallback for a user who never picked one). Old name kept, see CLAUDE.md. */
export const THEME_STORAGE_KEY = "blogai-theme";

/**
 * Each account keeps its own theme on this browser (audit 28/11 M-5), so signing out of a
 * dark-themed account and into another one no longer carries the theme over.
 * public/theme-init.js applies the same rule before the first paint; keep the two in sync.
 */
export function themeStorageKey(userId?: string | null) {
  return userId ? `${THEME_STORAGE_KEY}:${userId}` : THEME_STORAGE_KEY;
}

/** The signed-in user's id, read straight from the persisted auth store (shared must not import features). */
export function currentUserId(): string | null {
  try {
    const raw = localStorage.getItem("auth-storage");
    return raw ? (JSON.parse(raw)?.state?.user?.id ?? null) : null;
  } catch {
    return null;
  }
}

function isTheme(v: string | null): v is Theme {
  return v === "light" || v === "dark" || v === "system";
}

export function getSavedTheme(userId: string | null = currentUserId()): Theme {
  // an account that never picked a theme starts from the guest one (also keeps themes saved before M-5)
  const own = userId ? localStorage.getItem(themeStorageKey(userId)) : null;
  if (isTheme(own)) return own;
  const guest = localStorage.getItem(THEME_STORAGE_KEY);
  return isTheme(guest) ? guest : "system";
}

export function saveTheme(theme: Theme, userId: string | null = currentUserId()) {
  localStorage.setItem(themeStorageKey(userId), theme);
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
