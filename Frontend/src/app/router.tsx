import { lazy, Suspense } from "react";
import { Route, Routes } from "react-router-dom";
import ProtectedRoute from "@/app/routes/ProtectedRoute";
import AdminRoute from "@/app/routes/AdminRoute";
import Layout from "@/app/layouts/Layout";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
// Reading pages load with the app: they are what visitors and search engines open first.
import BlogDetailPage from "@/pages/BlogDetailPage";
import ExplorePage from "@/pages/ExplorePage";
import LandingPage from "@/pages/LandingPage";
import NotFoundPage from "@/pages/NotFoundPage";

// Everything else is a separate chunk, loaded on first visit, so a reader coming from a search
// result does not download the editor, chat or admin code (docs/seo.md: page speed).
const LoginPage = lazy(() => import("@/pages/LoginPage"));
const RegisterPage = lazy(() => import("@/pages/RegisterPage"));
const OAuth2Callback = lazy(() => import("@/pages/Oauth2Callback"));
const TwoFactorPage = lazy(() => import("@/pages/TwoFactorPage"));
const VerifyEmailPage = lazy(() => import("@/pages/VerifyEmailPage"));
const DashboardPage = lazy(() => import("@/pages/DashboardPage"));
const MessagingPage = lazy(() => import("@/pages/MessagingPage"));
const UserDetailPage = lazy(() => import("@/pages/UserDetailPage"));
const AdminPage = lazy(() => import("@/pages/AdminPage"));

export default function Router() {
  return (
    <Suspense fallback={<LoadingSpinner />}>
      <Routes>
        {/* No layout wrapper — full-screen pages */}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/oauth2/callback" element={<OAuth2Callback />} />
        <Route path="/auth/2fa-verify-otp-code" element={<TwoFactorPage />} />
        <Route path="/verify-email" element={<VerifyEmailPage />} />

        {/* Pages with Header + Footer layout */}
        <Route element={<Layout />}>
          <Route path="/" element={<LandingPage />} />
          <Route path="/explore" element={<ExplorePage />} />
          <Route path="/blog/:blogId" element={<BlogDetailPage />} />
          {/* unknown paths (U-1) */}
          <Route path="*" element={<NotFoundPage />} />
        </Route>

        <Route element={<ProtectedRoute />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/messages" element={<MessagingPage />} />
          <Route path="/user/:userId" element={<UserDetailPage />} />
          <Route element={<AdminRoute />}>
            <Route path="/admin" element={<AdminPage />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  );
}
