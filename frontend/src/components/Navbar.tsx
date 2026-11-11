import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import LanguageSwitcher from "./ui/LanguageSwitcher";
import { useState } from "react";
import { Link, NavLink, useLocation } from "react-router-dom";
import { ArrowUpRight, Menu } from "lucide-react";
import { useAuth } from "../auth/authContext";
import { homePathForRole } from "../api/auth";
import Brand from "./brand/Brand";
import Button from "./ui/Button";
import Modal from "./ui/Modal";

export default function Navbar() {
  useI18n();
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const destination = user ? homePathForRole(user.role) : "/login";
  const links = (
    <>
      <NavLink to="/" end onClick={() => setOpen(false)}>
        {t("The experience")}
      </NavLink>
      <Link to="/#workflow" onClick={() => setOpen(false)}>
        {t("How it works")}
      </Link>
      <NavLink to="/research" onClick={() => setOpen(false)}>
        {t("Field notes")}
      </NavLink>
    </>
  );
  return (
    <>
      <header
        className={`public-navbar ${pathname === "/" ? "public-navbar--home" : ""}`}
      >
        <Brand />
        <nav className="public-links" aria-label={t("Main navigation")}>
          {links}
        </nav>
        <div className="public-nav-actions">
          <LanguageSwitcher compact />
          <Link to={destination} className="public-enter">
            {user ? t("Your workspace") : t("Sign in")}
            <ArrowUpRight className="h-4 w-4" />
          </Link>
          <Button
            type="button"
            variant="ghost"
            className="public-menu-trigger"
            aria-label={t("Open main menu")}
            onClick={() => setOpen(true)}
          >
            <Menu className="h-5 w-5" />
          </Button>
        </div>
      </header>
      {open && (
        <Modal title={t("Explore RetailVision")} onClose={() => setOpen(false)}>
          <nav
            className="public-mobile-links"
            aria-label={t("Main navigation")}
          >
            {links}
            <Link to={destination} onClick={() => setOpen(false)}>
              {user ? t("Your workspace") : t("Sign in")}
              <ArrowUpRight />
            </Link>
          </nav>
        </Modal>
      )}
    </>
  );
}
