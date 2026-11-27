import { ArrowLeft } from "lucide-react";
import { Link, useLocation } from "react-router-dom";
import { homePathForRole } from "../../api/auth";
import { useAuth } from "../../auth/authContext";
import { useI18n } from "../../i18n/useI18n";

import { safeReturnTo, type ReturnLocation } from "../../config/returnLocation";

export default function BackLink({
  to,
  label = "Back",
  state,
}: {
  to: string;
  label?: string;
  state?: ReturnLocation;
}) {
  const { t } = useI18n();
  return (
    <Link className="page-back-link" to={to} state={state}>
      <ArrowLeft aria-hidden="true" />
      {t(label)}
    </Link>
  );
}

export function RouteBackLink() {
  const location = useLocation();
  const { user } = useAuth();
  let fallback: string | null = null;
  let label = "Back";
  if (/^\/products\/(new|[^/]+\/setup)$/.test(location.pathname)) {
    fallback = "/products";
    label = "Back to products";
  } else if (location.pathname === "/planograms/create") {
    fallback = "/planograms";
    label = "Back to planograms";
  } else if (/^\/planograms\/[^/]+\/edit$/.test(location.pathname)) {
    fallback = location.pathname.replace(/\/edit$/, "");
    label = "Back to planogram";
  } else if (/^\/planograms\/[^/]+$/.test(location.pathname)) {
    fallback = "/planograms";
    label = "Back to planograms";
  } else if (/^\/(results|processing)(\/|$)/.test(location.pathname)) {
    fallback = "/history";
    label = "Back to history";
  } else if (location.pathname === "/profile") {
    fallback = user ? homePathForRole(user.role) : "/";
    label = "Back to workspace";
  }
  if (!fallback) return null;
  const state = location.state as ReturnLocation | null;
  const requested = safeReturnTo(state?.returnTo, fallback);
  const to =
    requested === location.pathname + location.search ? fallback : requested;
  const destination = to.split("?")[0];
  if (destination === "/products") label = "Back to products";
  else if (destination === "/planograms") label = "Back to planograms";
  else if (destination === "/history") label = "Back to history";
  else if (/^\/planograms\/[^/]+$/.test(destination))
    label = "Back to planogram";
  else label = "Back to workspace";
  return (
    <div className="route-back">
      <BackLink to={to} label={label} state={state?.returnState} />
    </div>
  );
}
