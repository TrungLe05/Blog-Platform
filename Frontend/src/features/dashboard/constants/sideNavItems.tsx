import { Home, SquarePen, ChartNoAxesColumn, UserRound, Settings } from "lucide-react";
import { SideNavItem } from "@/features/dashboard/types/dashboard.types";

export const SIDE_ITEMS: SideNavItem[] = [
  { icon: <Home size={18} strokeWidth={1.6} />, label: "Home", href: "/" },
  { icon: <SquarePen size={18} strokeWidth={1.6} />, label: "Write", view: "write" },
  { icon: <ChartNoAxesColumn size={18} strokeWidth={1.6} />, label: "Stats", view: "stats" },
  { icon: <UserRound size={18} strokeWidth={1.6} />, label: "Profile", view: "profile" },
  { icon: <Settings size={18} strokeWidth={1.6} />, label: "Settings", view: "settings" },
];
