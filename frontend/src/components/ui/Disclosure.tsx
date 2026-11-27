import type { ReactNode } from "react";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";

export default function Disclosure({
  title,
  children,
  className = "",
}: {
  title: string;
  children: ReactNode;
  className?: string;
}) {
  useI18n();
  return (
    <details className={className}>
      <summary className="cursor-pointer text-sm font-medium text-lt-muted focus-visible:outline focus-visible:outline-2 focus-visible:outline-brand">
        {t(title)}
      </summary>
      <div className="mt-4">{children}</div>
    </details>
  );
}
