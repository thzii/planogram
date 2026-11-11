import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { ArrowUpRight } from "lucide-react";
import Navbar from "../components/Navbar";
import Brand from "../components/brand/Brand";
export function PublicFooter() {
  useI18n();
  return (
    <footer className="public-footer">
      <div className="public-footer-top">
        <Brand />
        <p>
          {t("See the shelf.")}
          <br />
          {t("Understand the bigger picture.")}
        </p>
        <div>
          <Link to="/research">
            {t("Research")}
            <ArrowUpRight />
          </Link>
          <Link to="/signup">
            {t("Start a workspace")}
            <ArrowUpRight />
          </Link>
          <Link to="/login">
            {t("Sign in")}
            <ArrowUpRight />
          </Link>
        </div>
      </div>
      <div className="public-footer-bottom">
        <span>{t("RetailVision · Shelf intelligence")}</span>
        <span>{t("Made for the details.")}</span>
      </div>
    </footer>
  );
}
export default function PublicLayout({
  children,
  className = "",
  footer = true,
}: {
  children: ReactNode;
  className?: string;
  footer?: boolean;
}) {
  useI18n();
  return (
    <div className={`public-page ${className}`}>
      <Navbar />
      {children}
      {footer && <PublicFooter />}
    </div>
  );
}
