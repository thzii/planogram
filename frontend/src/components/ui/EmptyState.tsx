import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import type { ReactNode } from "react";
import { PackageOpen } from "lucide-react";
export default function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: ReactNode;
}) {
  useI18n();
  return (
    <div className="empty-state">
      <span className="empty-state-mark">
        <PackageOpen className="h-7 w-7 stroke-1" />
      </span>
      <h2>{t(title)}</h2>
      <p>{t(description)}</p>
      {action}
    </div>
  );
}
