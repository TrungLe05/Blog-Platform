import { useState } from "react";
import { Eye, EyeOff } from "lucide-react";
import { toast } from "sonner";
import { authApi } from "@/features/auth/api/authApi";
import { extractApiError } from "@/shared/api/apiError";
import FieldLabel from "@/features/dashboard/components/settings/controls/FieldLabel";
import TextInput from "@/features/dashboard/components/settings/controls/TextInput";
import SaveButton from "@/features/dashboard/components/settings/controls/SaveButton";

export default function PasswordSection() {
  const [current, setCurrent] = useState("");
  const [newPwd, setNewPwd] = useState("");
  const [confirm, setConfirm] = useState("");
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [loading, setLoading] = useState(false);

  const handleSave = async () => {
    if (!current || !newPwd || !confirm) {
      toast.error("Please fill in all fields.");
      return;
    }
    if (newPwd !== confirm) {
      toast.error("New passwords do not match.");
      return;
    }
    if (newPwd.length < 8) {
      toast.error("Password must be at least 8 characters.");
      return;
    }
    setLoading(true);
    try {
      await authApi.changePassword({
        currentPassword: current,
        newPassword: newPwd,
        confirmPassword: confirm,
      });
      toast.success("Password changed successfully!");
      setCurrent("");
      setNewPwd("");
      setConfirm("");
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setLoading(false);
    }
  };

  const strength =
    newPwd.length === 0
      ? 0
      : newPwd.length < 6
        ? 1
        : newPwd.length < 10
          ? 2
          : 3;
  const strengthBar = ["", "bg-danger", "bg-[#d08a00]", "bg-brand"];
  const strengthLabels = ["", "Weak", "Fair", "Strong"];

  const eye = (shown: boolean, toggle: () => void, what: string) => (
    <button
      type="button"
      onClick={toggle}
      aria-label={shown ? `Hide ${what}` : `Show ${what}`}
      className="flex size-8 items-center justify-center rounded-full hover:bg-surface hover:text-foreground"
    >
      {shown ? <EyeOff size={15} /> : <Eye size={15} />}
    </button>
  );

  return (
    <div className="flex max-w-[520px] flex-col gap-4">
      <label className="block">
        <FieldLabel>Current password</FieldLabel>
        <TextInput
          type={showCurrent ? "text" : "password"}
          autoComplete="current-password"
          value={current}
          onChange={setCurrent}
          suffix={eye(showCurrent, () => setShowCurrent((v) => !v), "current password")}
        />
      </label>
      <div>
        <label className="block">
          <FieldLabel>New password</FieldLabel>
          <TextInput
            type={showNew ? "text" : "password"}
            autoComplete="new-password"
            placeholder="At least 8 characters"
            value={newPwd}
            onChange={setNewPwd}
            suffix={eye(showNew, () => setShowNew((v) => !v), "new password")}
          />
        </label>
        {newPwd.length > 0 && (
          <div className="mt-2 flex items-center gap-3">
            <div className="flex flex-1 gap-1" aria-hidden="true">
              {[1, 2, 3].map((i) => (
                <div key={i} className={`h-1 flex-1 rounded-full ${i <= strength ? strengthBar[strength] : "bg-surface-strong"}`} />
              ))}
            </div>
            <span className="text-xs text-muted-foreground">{strengthLabels[strength]}</span>
          </div>
        )}
      </div>
      <div>
        <label className="block">
          <FieldLabel>Confirm new password</FieldLabel>
          <TextInput
            type={showConfirm ? "text" : "password"}
            autoComplete="new-password"
            value={confirm}
            onChange={setConfirm}
            suffix={eye(showConfirm, () => setShowConfirm((v) => !v), "password confirmation")}
          />
        </label>
        {confirm.length > 0 && newPwd !== confirm && <p className="field-error mt-1.5">Passwords do not match.</p>}
      </div>
      <div>
        <SaveButton onClick={handleSave} loading={loading} label="Update password" />
      </div>
    </div>
  );
}
