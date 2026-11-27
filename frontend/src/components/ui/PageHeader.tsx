import type { ReactNode } from "react";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
export default function PageHeader({
  title,
  actions,
}: {
  title: string;
  actions?: ReactNode;
}) {
  useI18n();
  return (
    <header className="page-header">
      <div>
        <h1>{t(title)}</h1>
      </div>
      {actions && (
        <div className="flex shrink-0 flex-wrap items-center gap-3">
          {actions}
        </div>
      )}
    </header>
  );
}
