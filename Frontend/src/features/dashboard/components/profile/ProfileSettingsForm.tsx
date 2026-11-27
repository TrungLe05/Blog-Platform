import { Check } from "lucide-react";

interface ProfileSettingsFormProps {
  form: { fullName: string; email: string; avatarUrl: string };
  saved: boolean;
  onFormChange: (key: string, value: string) => void;
  onSave: () => void;
}

function ProfileSettingsForm({ form, saved, onFormChange, onSave }: ProfileSettingsFormProps) {
  return (
    <section id="dash-edit-panel" className="panel flex scroll-mt-6 flex-col gap-4 p-6">
      <div className="flex flex-col gap-1">
        <h2 className="text-base font-semibold">Profile</h2>
        <p className="text-[13px] text-muted-foreground">Shown on your stories and your public page.</p>
      </div>
      <label className="field">
        Full name
        <input
          className="input"
          autoComplete="name"
          value={form.fullName}
          onChange={(e) => onFormChange("fullName", e.target.value)}
        />
      </label>
      <label className="field">
        Email
        <input className="input" value={form.email} disabled />
      </label>
      <div>
        <button type="button" onClick={onSave} className="btn btn-primary">
          {saved ? (
            <>
              <Check size={15} /> Saved
            </>
          ) : (
            "Save profile"
          )}
        </button>
      </div>
    </section>
  );
}

export default ProfileSettingsForm;
