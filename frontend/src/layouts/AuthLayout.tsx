import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useLocation } from "react-router-dom";
import BackLink from "../components/ui/BackLink";
import type { ReactNode } from "react";
import PublicLayout from "./PublicLayout";
import ShelfMotion from "../features/home/ShelfMotion";
export default function AuthLayout({
  eyebrow,
  story,
  description,
  title,
  subtitle,
  children,
  footer,
  onboarding = false,
}: {
  eyebrow: string;
  story: ReactNode;
  description: string;
  title: string;
  subtitle: string;
  children: ReactNode;
  footer?: ReactNode;
  onboarding?: boolean;
}) {
  useI18n();
  const { pathname } = useLocation();
  const hasBack = ["/forgot-password", "/reset-password"].includes(pathname);
  return (
    <PublicLayout footer={false} className="auth-page">
      <main className="auth-shell">
        <section className="auth-story">
          <span className="eyebrow">
            {t("RetailVision / ")}
            {t(eyebrow)}
          </span>
          <h1>{story}</h1>
          <p>{t(description)}</p>
          {onboarding && (
            <div className="auth-steps">
              <span>{t("01 Request")}</span>
              <i />
              <span>{t("02 Review")}</span>
              <i />
              <span>{t("03 Your workspace")}</span>
            </div>
          )}
          <ShelfMotion compact />
        </section>
        <section className="auth-form-area">
          {hasBack && <BackLink to="/login" label={t("Back to sign in")} />}
          <span className="eyebrow">{t(eyebrow)}</span>
          <h2>{t(title)}</h2>
          <p className="auth-form-description">{subtitle}</p>
          {children}
          {footer && <div className="auth-bottom">{footer}</div>}
        </section>
      </main>
    </PublicLayout>
  );
}
