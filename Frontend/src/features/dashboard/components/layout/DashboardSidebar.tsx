import { Link, useSearchParams } from "react-router-dom";
import { ActiveView } from "@/features/dashboard/types/dashboard.types";
import { SIDE_ITEMS } from "@/features/dashboard/constants/sideNavItems";

const VALID_VIEWS: ActiveView[] = ["write", "stats", "profile", "settings"];

const itemClass = (active: boolean) =>
  `flex h-10 w-full items-center gap-3 rounded-lg px-3 text-sm transition-colors ${
    active ? "bg-surface font-semibold text-foreground" : "text-muted-foreground hover:bg-surface hover:text-foreground"
  }`;

export function DashboardSidebar() {
  const [searchParams, setSearchParams] = useSearchParams();
  const viewParam = searchParams.get("view") as ActiveView;
  const activeView: ActiveView = VALID_VIEWS.includes(viewParam) ? viewParam : "write";
  const goToView = (view: ActiveView) => setSearchParams({ view }, { replace: true });

  return (
    <nav aria-label="Dashboard" className="hidden w-60 shrink-0 flex-col gap-0.5 border-r border-border px-4 py-6 lg:flex">
      {SIDE_ITEMS.map((item) =>
        item.href ? (
          <Link key={item.label} to={item.href} className={itemClass(false)}>
            {item.icon}
            {item.label}
          </Link>
        ) : (
          <button
            key={item.label}
            type="button"
            onClick={() => goToView(item.view!)}
            aria-current={activeView === item.view ? "page" : undefined}
            className={itemClass(activeView === item.view)}
          >
            {item.icon}
            {item.label}
          </button>
        ),
      )}
    </nav>
  );
}

export default DashboardSidebar;
