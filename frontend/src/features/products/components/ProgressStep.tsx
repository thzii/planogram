import { AlertTriangle, CheckCircle2, LoaderCircle } from "lucide-react";
import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";

export default function ProgressStep({
  label,
  detail,
  state,
}: {
  label: string;
  detail: string;
  state: "complete" | "active" | "pending" | "failed";
}) {
  useI18n();
  const styles =
    state === "complete"
      ? "border-green-200 bg-green-50 text-green-700"
      : state === "active"
        ? "border-amber-200 bg-amber-50 text-amber-700"
        : state === "failed"
          ? "border-red-200 bg-red-50 text-red-700"
          : "border-lt-border bg-lt-elevated text-lt-muted";
  return (
    <div className={`rounded-xl border p-4 ${styles}`}>
      <div className="flex items-center gap-2 text-sm font-semibold">
        {state === "complete" ? (
          <CheckCircle2 className="w-4 h-4" />
        ) : state === "active" ? (
          <LoaderCircle className="w-4 h-4 animate-spin" />
        ) : state === "failed" ? (
          <AlertTriangle className="w-4 h-4" />
        ) : (
          <span className="w-4 h-4 rounded-full border border-current" />
        )}
        {t(label)}
      </div>
      <p className="mt-2 text-xs opacity-80 truncate" title={detail}>
        {t(detail)}
      </p>
    </div>
  );
}
