import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import type { ReactNode } from "react";
export default function StatCard({
  label,
  value,
  detail,
  icon,
  accent = false,
}: {
  label: string;
  value: ReactNode;
  detail?: string;
  icon?: ReactNode;
  accent?: boolean;
}) {
  useI18n();
  return (
    <div className="stat-card">
      <div>
        <p className="stat-card-label">{t(label)}</p>
        <p className={`stat-card-value ${accent ? "is-accent" : ""}`}>
          {value}
        </p>
        {detail && <p className="stat-card-detail">{t(detail)}</p>}
      </div>
      {icon && <span className="stat-card-icon">{icon}</span>}
    </div>
  );
}
