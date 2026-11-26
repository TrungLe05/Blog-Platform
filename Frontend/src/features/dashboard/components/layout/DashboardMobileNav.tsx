import { Link, useSearchParams } from "react-router-dom";
import { SIDE_ITEMS } from "@/features/dashboard/constants/sideNavItems";
import { ActiveView } from "@/features/dashboard/types/dashboard.types";

const VALID_VIEWS: ActiveView[] = ["write", "stats", "profile", "settings"];

export function DashboardMobileNav() {
  const [searchParams, setSearchParams] = useSearchParams();
  const viewParam = searchParams.get("view") as ActiveView;
  const activeView: ActiveView = VALID_VIEWS.includes(viewParam) ? viewParam : "write";
  const goToView = (view: ActiveView) => setSearchParams({ view }, { replace: true });

  return (
    <nav
      aria-label="Dashboard"
      className="fixed inset-x-0 bottom-0 z-40 flex border-t border-border bg-background/95 backdrop-blur lg:hidden"
      style={{ paddingBottom: "env(safe-area-inset-bottom)" }}
    >
      {SIDE_ITEMS.map((item) => {
        const isActive = item.view ? activeView === item.view : false;
        const content = (
          <span
            className={`flex flex-1 flex-col items-center justify-center gap-1 py-2 text-[11px] transition-colors ${
              isActive ? "font-semibold text-foreground" : "text-muted-foreground"
            }`}
          >
            {item.icon}
            {item.label}
          </span>
        );
        return item.href ? (
          <Link to={item.href} key={item.label} className="flex flex-1">
            {content}
          </Link>
        ) : (
          <button
            key={item.label}
            type="button"
            onClick={() => goToView(item.view!)}
            aria-current={isActive ? "page" : undefined}
            className="flex flex-1"
          >
            {content}
          </button>
        );
      })}
    </nav>
  );
}

export default DashboardMobileNav;
