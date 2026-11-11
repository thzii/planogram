import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import type { ReactNode } from "react";
import SectionLabel from "../SectionLabel";
export default function PageHeader({
  eyebrow,
  title,
  description,
  actions,
}: {
  eyebrow: string;
  title: string;
  description?: string;
  actions?: ReactNode;
}) {
  useI18n();
  return (
    <header className="page-header">
      <div>
        <SectionLabel>{t(eyebrow)}</SectionLabel>
        <h1>{t(title)}</h1>
        {description && <p>{t(description)}</p>}
      </div>
      {actions && (
        <div className="flex shrink-0 flex-wrap items-center gap-3">
          {actions}
        </div>
      )}
    </header>
  );
}
