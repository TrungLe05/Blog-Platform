import { Navigate, Outlet } from "react-router-dom";
import useAuthStore from "@/features/auth/stores/authStore";

/**
 * Inside ProtectedRoute: only ADMIN accounts reach /admin. This only hides the page; the backend
 * checks the role (and 2FA) on every /admin call (docs/admin-roadmap.md §1.4).
 */
export default function AdminRoute() {
  const user = useAuthStore((s) => s.user);
  return user?.role === "ADMIN" ? <Outlet /> : <Navigate to="/dashboard" replace />;
}
