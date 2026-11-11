import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { Link } from "react-router-dom";
import { ArrowUpRight } from "lucide-react";
import PublicLayout from "./PublicLayout";
export default function StateLayout({
  code,
  title,
  description,
  to,
  action,
}: {
  code: string;
  title: string;
  description: string;
  to: string;
  action: string;
}) {
  useI18n();
  return (
    <PublicLayout>
      <main className="state-page">
        <div>
          <span className="eyebrow">{t("A little out of place")}</span>
          <div className="state-number">{code}</div>
          <div className="state-shelf" aria-hidden="true">
            <span />
            <span />
            <span />
            <span />
          </div>
          <h1>{t(title)}</h1>
          <p>{t(description)}</p>
          <Link to={to} className="editorial-cta">
            {t(action)}
            <span>
              <ArrowUpRight />
            </span>
          </Link>
        </div>
      </main>
    </PublicLayout>
  );
}
