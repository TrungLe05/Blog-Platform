import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import useAuthStore from "@/features/auth/stores/authStore";
import { authApi } from "@/features/auth/api/authApi";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/shared/components/ui/dialog";

export function Enable2FADialog() {
  const [open, setOpen] = useState(false);
  const [, setSearchParams] = useSearchParams();

  useEffect(() => {
    const fetch2FAStatus = async () => {
      try {
        const { user } = useAuthStore.getState();
        const key = `2fa-dialog-seen-${user?.id}`;
        if (localStorage.getItem(key) === "true") return;
        const { data } = await authApi.get2FAStatus();
        if (!data.result) setOpen(true);
      } catch (err) {
        console.error(err);
      }
    };
    fetch2FAStatus();
  }, []);

  const markSeen = () => {
    const { user } = useAuthStore.getState();
    localStorage.setItem(`2fa-dialog-seen-${user?.id}`, "true");
  };

  const dismiss = () => {
    markSeen();
    setOpen(false);
  };

  const enable = () => {
    markSeen();
    setOpen(false);
    setSearchParams({ view: "settings" }, { replace: true });
  };

  return (
    <Dialog open={open} onOpenChange={dismiss}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Turn on two-factor authentication</DialogTitle>
          <DialogDescription>
            Ask for a code from your authenticator app at every sign-in, so a leaked password is not enough to
            get into your account.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter className="flex justify-end gap-2">
          <button type="button" className="btn btn-ghost" onClick={dismiss}>
            Not now
          </button>
          <button type="button" className="btn btn-primary" onClick={enable}>
            Set it up
          </button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

export default Enable2FADialog;
