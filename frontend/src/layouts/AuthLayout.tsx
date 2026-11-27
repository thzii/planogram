import type { ReactNode } from "react";
import { useLocation } from "react-router-dom";
import BackLink from "../components/ui/BackLink";
import ShelfMotion from "../features/home/ShelfMotion";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import PublicLayout from "./PublicLayout";
export default function AuthLayout({
  title,
  children,
  footer,
}: {
  title: string;
  children: ReactNode;
  footer?: ReactNode;
}) {
  useI18n();
  const { pathname } = useLocation();
  const hasBack = ["/forgot-password", "/reset-password"].includes(pathname);
  return (
    <PublicLayout footer={false} className="auth-page">
      <main className="auth-shell">
        <section className="auth-story">
          <ShelfMotion compact />
        </section>
        <section className="auth-form-area">
          {hasBack && <BackLink to="/login" label={t("Back to sign in")} />}
          <h1>{t(title)}</h1>
          {children}
          {footer && <div className="auth-bottom">{footer}</div>}
        </section>
      </main>
    </PublicLayout>
  );
}
