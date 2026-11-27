import { PackageOpen } from "lucide-react";
import type { ReactNode } from "react";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
export default function EmptyState({
  title,
  action,
}: {
  title: string;
  action?: ReactNode;
}) {
  useI18n();
  return (
    <div className="empty-state">
      <span className="empty-state-mark">
        <PackageOpen className="h-7 w-7 stroke-1" />
      </span>
      <h2>{t(title)}</h2>
      {action}
    </div>
  );
}
