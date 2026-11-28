import { User } from "@/features/user/types/user.types";
import { create } from "zustand";
import { persist } from "zustand/middleware";
import useWebSocketStore from "@/shared/realtime/websocketStore";
import { applyTheme, getSavedTheme } from "@/shared/lib/theme";

interface AuthState {
  accessToken: string | null;
  tempToken: string | null;
  user: User | null;
  _hasHydrated: boolean;
  setAuth: (accessToken: string, tempToken: string, user: AuthState["user"]) => void;
  setHasHydrated: (state: boolean) => void;
  setUser: (user: AuthState["user"]) => void;
  logout: () => void;
}

const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      accessToken: null,
      tempToken: null,
      user: null,
      _hasHydrated: false,
      setAuth: (accessToken, tempToken, user) => {
        set({ accessToken, tempToken, user });
        applyTheme(getSavedTheme(user?.id ?? null)); // each account has its own theme (M-5)
      },
      setHasHydrated: (state) => set({ _hasHydrated: state }),
      setUser: (user) => {
        set((state) => ({ ...state, user }));
        applyTheme(getSavedTheme(user?.id ?? null));
      },
      logout: () => {
        // Close the STOMP session too: otherwise the next login in this tab reuses the
        // previous user's socket and notifications (connect() skips an active client).
        useWebSocketStore.getState().disconnect();
        // Leftovers from before the refresh token moved into an httpOnly cookie
        localStorage.removeItem("refreshToken");
        localStorage.removeItem("temp-token");
        set({ accessToken: null, tempToken: null, user: null });
        applyTheme(getSavedTheme(null)); // back to the guest theme
      },
    }),
    {
      name: "auth-storage",
      onRehydrateStorage: () => (state) => {
        state?.setHasHydrated(true);
      },
    },
  ),
);

export default useAuthStore;
