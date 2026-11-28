import { useNavigate, useSearchParams } from "react-router-dom";
import Logo from "@/shared/components/common/Logo";
import { MessageCircle } from "lucide-react";
import { NotificationBell } from "@/features/notifications/components/NotificationBell";
import { AvatarDropdown } from "@/features/auth/components/AvatarDropdown";
import { WriteView } from "@/features/dashboard/views/WriteView";
import { ProfileView } from "@/features/dashboard/views/ProfileView";
import { DashboardSidebar } from "@/features/dashboard/components/layout/DashboardSidebar";
import { DashboardMobileNav } from "@/features/dashboard/components/layout/DashboardMobileNav";
import { ActiveView } from "@/features/dashboard/types/dashboard.types";
import SettingsView from "@/features/dashboard/views/SettingsView";
import Enable2FADialog from "@/features/auth/components/TwoFAPromptDialog";
import StatsView from "@/features/dashboard/views/StatsView";
import { AccountNotice } from "@/features/dashboard/components/AccountNotice";
import { useSeo } from "@/shared/lib/seo";


const VALID_VIEWS: ActiveView[] = ["write", "stats", "profile", "settings"];

function DashboardPage() {
  useSeo({ title: "Dashboard", noindex: true });
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const viewParam = searchParams.get("view") as ActiveView;
  const activeView: ActiveView = VALID_VIEWS.includes(viewParam)
    ? viewParam
    : "write";

  const goToSettings = () =>
    setSearchParams({ view: "settings" }, { replace: true });

  return (
    <div className="flex h-screen flex-col bg-background text-foreground">
      <header className="z-50 flex h-15 shrink-0 items-center justify-between border-b border-border px-4 sm:px-6">
        <Logo />
        <div className="flex items-center gap-1">
          <button onClick={() => navigate("/messages")} aria-label="Messages" className="icon-btn">
            <MessageCircle size={20} strokeWidth={1.6} />
          </button>
          <NotificationBell />
          <div className="ml-2">
            <AvatarDropdown onSettingsClick={goToSettings} />
          </div>
        </div>
      </header>
      <AccountNotice />

      <div className="flex flex-1 overflow-hidden">
        <DashboardSidebar />
        <div className="flex flex-1 flex-col overflow-hidden pb-16 lg:pb-0">
          {activeView === "write" && <WriteView />}
          {activeView === "stats" && <StatsView />}
          {activeView === "profile" && <ProfileView />}
          {activeView === "settings" && <SettingsView />}
        </div>
      </div>

      <DashboardMobileNav />
      <Enable2FADialog />
    </div>
  );
}

export default DashboardPage;
