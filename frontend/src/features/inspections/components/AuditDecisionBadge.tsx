import { t } from "../../../i18n/core";

export default function AuditDecisionBadge({
  decision,
  reviewRequired,
}: {
  decision?: string | null;
  reviewRequired?: boolean | null;
}) {
  if (!decision) return null;
  const label =
    decision === "PASS"
      ? "Compliant"
      : decision === "FAIL"
        ? "Non-compliant"
        : "Review required";
  const color =
    decision === "PASS"
      ? "bg-emerald-50 text-emerald-800 border-emerald-200"
      : decision === "FAIL"
        ? "bg-red-50 text-red-800 border-red-200"
        : "bg-amber-50 text-amber-900 border-amber-200";
  return (
    <span
      className={`inline-flex flex-wrap items-center gap-1 rounded-lg border px-2 py-1 text-xs font-semibold ${color}`}
    >
      {t(label)}
      {decision === "FAIL" && reviewRequired
        ? ` · ${t("Further review needed")}`
        : ""}
    </span>
  );
}
