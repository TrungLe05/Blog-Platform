import { NotificationBell } from "@/features/notifications/components/NotificationBell";
import UserSearchBox from "@/features/user/components/UserSearchBox";
import { AvatarDropdown } from "@/features/auth/components/AvatarDropdown";
import useAuthStore from "@/features/auth/stores/authStore";
import Logo from "@/shared/components/common/Logo";
import { Compass, Menu, MessageCircle, SquarePen, X } from "lucide-react";
import { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";

export default function Header() {
  const [isMobileMenuOpen, setMobileMenuOpen] = useState(false);
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const closeMenu = () => setMobileMenuOpen(false);

  return (
    <header className="sticky top-0 z-50 border-b border-border bg-background/95 backdrop-blur supports-[backdrop-filter]:bg-background/85">
      {/* ── Desktop ─────────────────────────────────────── */}
      <div className="mx-auto hidden h-15 max-w-[1336px] items-center gap-5 px-6 lg:flex">
        <Logo />
        <div className="w-64">
          <UserSearchBox />
        </div>
        <div className="flex-1" />

        <NavLink
          to="/explore"
          className={({ isActive }) =>
            `flex h-10 items-center gap-2 px-2 text-sm transition-colors hover:text-foreground ${
              isActive ? "text-foreground" : "text-muted-foreground"
            }`
          }
        >
          <Compass size={19} strokeWidth={1.6} />
          Explore
        </NavLink>
        <Link
          to="/dashboard"
          className="flex h-10 items-center gap-2 px-2 text-sm text-muted-foreground transition-colors hover:text-foreground"
        >
          <SquarePen size={19} strokeWidth={1.6} />
          Write
        </Link>

        {user ? (
          <div className="flex items-center gap-1">
            <button
              onClick={() => navigate("/messages")}
              aria-label="Messages"
              className="icon-btn"
            >
              <MessageCircle size={20} strokeWidth={1.6} />
            </button>
            <NotificationBell />
            <div className="ml-2">
              <AvatarDropdown />
            </div>
          </div>
        ) : (
          <div className="flex items-center gap-2">
            <Link to="/login" className="btn btn-ghost btn-sm">
              Sign in
            </Link>
            <Link to="/register" className="btn btn-primary btn-sm">
              Get started
            </Link>
          </div>
        )}
      </div>

      {/* ── Mobile: logo + actions + hamburger ──────────── */}
      <div className="flex h-14 items-center justify-between px-4 lg:hidden">
        <Logo className="text-[22px]" />
        <div className="flex items-center gap-1">
          {user && <NotificationBell />}
          {user && <AvatarDropdown />}
          <button
            className="icon-btn"
            onClick={() => setMobileMenuOpen(!isMobileMenuOpen)}
            aria-label={isMobileMenuOpen ? "Close menu" : "Open menu"}
            aria-expanded={isMobileMenuOpen}
          >
            {isMobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </div>

      {/* ── Mobile menu ─────────────────────────────────── */}
      {isMobileMenuOpen && (
        <div className="border-t border-border bg-background lg:hidden">
          <div className="px-4 py-3">
            <UserSearchBox onClose={closeMenu} />
          </div>
          <nav className="flex flex-col">
            {[
              { label: "Explore", href: "/explore" },
              { label: "Messages", href: "/messages" },
              { label: "Dashboard", href: "/dashboard" },
            ].map((item) => (
              <Link
                key={item.label}
                to={item.href}
                className="border-b border-border px-6 py-3 text-sm font-medium transition-colors hover:bg-surface"
                onClick={closeMenu}
              >
                {item.label}
              </Link>
            ))}
          </nav>
          <div className="flex gap-2 px-4 py-4">
            {user ? (
              <Link to="/dashboard" onClick={closeMenu} className="btn btn-primary w-full">
                <SquarePen size={15} />
                Start writing
              </Link>
            ) : (
              <>
                <Link to="/login" onClick={closeMenu} className="btn btn-outline flex-1">
                  Sign in
                </Link>
                <Link to="/register" onClick={closeMenu} className="btn btn-primary flex-1">
                  Get started
                </Link>
              </>
            )}
          </div>
        </div>
      )}
    </header>
  );
}
