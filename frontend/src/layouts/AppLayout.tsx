import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { RouteBackLink } from "../components/ui/BackLink";
import LanguageSwitcher from "../components/ui/LanguageSwitcher";
import { useState } from "react";
import {
  Link,
  NavLink,
  Outlet,
  useLocation,
  useNavigate,
} from "react-router-dom";
import {
  ArrowUpRight,
  ChevronRight,
  LogOut,
  Menu,
  UserRound,
  X,
} from "lucide-react";
import { useAuth } from "../auth/authContext";
import { apiErrorMessage } from "../api/errors";
import { navigation, pageTitle } from "../config/navigation";
import { useFeedback } from "../components/feedback/feedbackContext";
import Brand from "../components/brand/Brand";
import Button from "../components/ui/Button";
import Modal from "../components/ui/Modal";
export default function AppLayout() {
  useI18n();
  const { user, logout } = useAuth();
  const { notify } = useFeedback();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [signingOut, setSigningOut] = useState(false);
  if (!user) return <Outlet />;
  const signOut = async () => {
    if (signingOut) return;
    setSigningOut(true);
    const pending = logout();
    navigate("/login", { replace: true });
    try {
      await pending;
    } catch (error) {
      notify(
        apiErrorMessage(error, t("The server could not confirm sign-out.")),
        "error",
      );
    } finally {
      setSigningOut(false);
    }
  };
  const links = navigation.filter((item) => item.roles.includes(user.role));
  const nav = (
    <>
      <Brand to="/" onClick={() => setMobileOpen(false)} />
      <p className="sidebar-label">
        {t("The workspace / ")}
        {links.length.toString().padStart(2, "0")}
      </p>
      <nav aria-label={t("Workspace navigation")} className="space-y-1">
        {links.map(({ label, path, icon: Icon }, index) => (
          <NavLink
            key={path}
            to={path}
            onClick={() => setMobileOpen(false)}
            className={({ isActive }) =>
              `sidebar-link ${isActive ? "is-active" : ""}`
            }
          >
            <Icon />
            <span>{t(label)}</span>
            <span className="nav-index" aria-hidden="true">
              {(index + 1).toString().padStart(2, "0")}
            </span>
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-footer">
        <Link
          to="/"
          onClick={() => setMobileOpen(false)}
          className="sidebar-home"
        >
          {t("Back to the experience")}
          <ArrowUpRight />
        </Link>
        <NavLink
          to="/profile"
          onClick={() => setMobileOpen(false)}
          className="sidebar-account"
        >
          <span className="account-avatar">
            {(user.fullName || user.username).slice(0, 1).toUpperCase()}
          </span>
          <span className="min-w-0 flex-1">
            <strong className="block truncate">
              {user.fullName || user.username}
            </strong>
            <small className="mt-1 block truncate">
              {t(user.role.replaceAll("_", " "))}
            </small>
          </span>
        </NavLink>
        <button
          type="button"
          disabled={signingOut}
          onClick={() => void signOut()}
          className="sidebar-signout"
        >
          <LogOut className="h-3 w-3" />
          {t("Sign out")}
        </button>
      </div>
    </>
  );
  return (
    <div className="app-shell" data-workspace-page={pathname.split("/")[1]}>
      <a href="#workspace-content" className="skip-link">
        {t("Skip to content")}
      </a>
      <aside className="workspace-sidebar">{nav}</aside>
      <div className="workspace-body">
        <header className="workspace-topbar">
          <div className="workspace-crumb">
            <Button
              type="button"
              variant="ghost"
              aria-label={t("Open navigation")}
              className="p-2 lg:hidden"
              onClick={() => setMobileOpen(true)}
            >
              <Menu className="h-5 w-5" />
            </Button>
            <span>{t("RV / Workspace")}</span>
            <ChevronRight />
            <strong>{t(pageTitle(pathname))}</strong>
          </div>
          <div className="workspace-topbar-actions">
            <LanguageSwitcher />
            <Link to="/profile" className="workspace-profile">
              <span>{user.fullName || user.username}</span>
              <span className="account-avatar">
                <UserRound className="h-3.5 w-3.5" />
              </span>
            </Link>
          </div>
        </header>
        <div id="workspace-content" tabIndex={-1} className="workspace-content">
          <RouteBackLink />
          <Outlet />
        </div>
        <footer className="workspace-footer">
          <span>{t("RetailVision / Every detail in place.")}</span>
          <span>{t("Retail intelligence")}</span>
        </footer>
      </div>
      {mobileOpen && (
        <Modal title={t("Your workspace")} onClose={() => setMobileOpen(false)}>
          <div className="mobile-sidebar">{nav}</div>
          <Button
            type="button"
            variant="secondary"
            className="mt-4 w-full"
            onClick={() => setMobileOpen(false)}
          >
            <X className="h-4 w-4" />
            {t("Close menu")}
          </Button>
        </Modal>
      )}
    </div>
  );
}
