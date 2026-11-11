import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
export default function Skeleton({ count = 6 }: { count?: number }) {
  useI18n();
  return (
    <div
      role="status"
      aria-label={t("Loading content")}
      className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3"
    >
      <span className="sr-only">{t("Loading content...")}</span>
      {Array.from({ length: count }, (_, index) => (
        <div key={index} aria-hidden="true" className="lt-card space-y-4 p-5">
          <div className="skeleton h-36 rounded-xl" />
          <div className="skeleton h-4 w-2/3 rounded" />
          <div className="skeleton h-3 w-1/2 rounded" />
          <div className="skeleton h-3 w-4/5 rounded" />
        </div>
      ))}
    </div>
  );
}
