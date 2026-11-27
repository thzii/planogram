import { CircleAlert, CircleCheck, Info } from "lucide-react";
import type { ReactNode } from "react";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";

type Props = {
  children: ReactNode;
  tone?: "error" | "success" | "info" | "warning";
  className?: string;
  role?: "alert" | "status";
};
export default function Alert({
  children,
  tone = "error",
  className = "",
  role,
}: Props) {
  useI18n();
  const Icon =
    tone === "success" ? CircleCheck : tone === "info" ? Info : CircleAlert;
  return (
    <div
      role={role || (tone === "error" ? "alert" : "status")}
      className={`ui-alert ui-alert--${tone} ${className}`}
    >
      <Icon aria-hidden="true" className="mt-0.5 h-4 w-4 shrink-0" />
      <div className="min-w-0 flex-1">
        {Array.isArray(children)
          ? children.map((child) =>
              typeof child === "string" ? t(child) : child,
            )
          : typeof children === "string"
            ? t(children)
            : children}
      </div>
    </div>
  );
}
