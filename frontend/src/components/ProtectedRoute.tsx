import { Link, Navigate, Outlet } from "react-router-dom";
import { homePathForRole, type UserRole } from "../api/auth";
import { logApiError } from "../api/errors";
import { useAuth } from "../auth/authContext";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { BrandMark } from "./brand/Brand";
import Alert from "./ui/Alert";
import Button from "./ui/Button";
export default function ProtectedRoute({
  roles,
}: {
  roles?: readonly UserRole[];
}) {
  useI18n();
  const { status, user, verifySession, logout } = useAuth();
  if (status === "loading")
    return (
      <div role="status" className="session-gate">
        <BrandMark />
        <p>{t("Finding your workspace…")}</p>
        <span />
      </div>
    );
  if (status === "error")
    return (
      <div className="session-gate">
        <BrandMark />
        <h1>{t("A moment to reconnect.")}</h1>
        <Alert>
          {t("Your session could not be verified. Please try again.")}
        </Alert>
        <Button
          type="button"
          variant="primary"
          onClick={() => void verifySession()}
        >
          {t("Try again")}
        </Button>
        <Link
          to="/login"
          onClick={() =>
            void logout().catch((error) =>
              logApiError("Logout request failed", error),
            )
          }
        >
          {t("Sign in again ↗")}
        </Link>
      </div>
    );
  if (status !== "authenticated" || !user)
    return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role))
    return (
      <div className="session-gate">
        <BrandMark />
        <h1>{t("A different workspace.")}</h1>
        <Alert tone="info">
          {t("Your account does not have access to this page.")}
        </Alert>
        <Link to={homePathForRole(user.role)} className="ui-link-button">
          {t("Back to your workspace ↗")}
        </Link>
      </div>
    );
  return <Outlet />;
}
