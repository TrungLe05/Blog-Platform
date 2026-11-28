import PasswordSection from "@/features/dashboard/components/settings/sections/PasswordSection";
import NotificationsSection from "@/features/dashboard/components/settings/sections/NotificationsSection";
import LanguageSection from "@/features/dashboard/components/settings/sections/LanguageSection";
import AppearanceSection from "@/features/dashboard/components/settings/sections/AppearanceSection";
import TwoFASection from "@/features/dashboard/components/settings/sections/TwoFASection";

const SECTIONS: { id: string; title: string; description: string; body: React.ReactNode }[] = [
  {
    id: "settings-password",
    title: "Password",
    description: "At least 8 characters.",
    body: <PasswordSection />,
  },
  {
    id: "settings-2fa",
    title: "Two-factor authentication",
    description: "A code from your authenticator app at every sign-in.",
    body: <TwoFASection />,
  },
  {
    id: "settings-appearance",
    title: "Appearance",
    description: "Theme for your account on this device.",
    body: <AppearanceSection />,
  },
  {
    id: "settings-language",
    title: "Language",
    description: "Interface language.",
    body: <LanguageSection />,
  },
  {
    id: "settings-notifications",
    title: "Notifications",
    description: "Real-time alerts in the bell menu.",
    body: <NotificationsSection />,
  },
];

/** One scrolling page; the tab row jumps to a section. Profile details are edited in the Profile view. */
export default function SettingsView() {
  const jumpTo = (id: string) => document.getElementById(id)?.scrollIntoView({ behavior: "smooth", block: "start" });

  return (
    <div className="h-full overflow-auto">
      <div className="mx-auto max-w-[1000px] px-5 pb-20 pt-10 sm:px-10">
        <h1 className="mb-2 text-[32px] font-bold tracking-tight">Settings</h1>
        <nav aria-label="Settings sections" className="tabs">
          {SECTIONS.map((s) => (
            <button key={s.id} type="button" className="tab" onClick={() => jumpTo(s.id)}>
              {s.title}
            </button>
          ))}
        </nav>

        {SECTIONS.map((s, i) => (
          <section
            key={s.id}
            id={s.id}
            aria-labelledby={`${s.id}-title`}
            className={`flex scroll-mt-4 flex-wrap gap-x-12 gap-y-5 py-8 ${i < SECTIONS.length - 1 ? "border-b border-border" : ""}`}
          >
            <div className="flex max-w-[260px] flex-[1_1_220px] flex-col gap-1.5">
              <h2 id={`${s.id}-title`} className="text-base font-semibold">
                {s.title}
              </h2>
              <p className="text-[13px] leading-relaxed text-muted-foreground">{s.description}</p>
            </div>
            <div className="min-w-0 flex-[999_1_380px]">{s.body}</div>
          </section>
        ))}
      </div>
    </div>
  );
}
