import type { ComplianceResult } from "../../../api/inspections";
import SectionLabel from "../../../components/SectionLabel";
import { t } from "../../../i18n/core";
import AuditDecisionBadge from "./AuditDecisionBadge";

const ruleLabels: Record<string, string> = {
  CONFIGURATION: "Audit configuration",
  CAPTURE_SCOPE: "Photo coverage",
  SKU_PRESENCE: "Required product",
  BLOCK_PLACEMENT: "Product placement",
  FACING_COUNT: "Facing count",
  UNAUTHORIZED_PRODUCTS: "Unauthorized products",
  EXTRA_BLOCKS: "Excess product blocks",
  RECOGNITION: "Product recognition",
  ADJACENCY: "Required adjacency",
};
const metricLabels: Record<string, string> = {
  presence: "Product presence:",
  placement: "Block placement:",
  facingAccuracy: "Facing accuracy:",
  adjacency: "Adjacency compliance:",
};
export default function AuditSummary({
  comparison,
  onSelectObject,
}: {
  comparison: ComplianceResult;
  onSelectObject: (id: string) => void;
}) {
  const issues =
    comparison.ruleResults?.filter((r) => r.status !== "PASS") ?? [];
  return (
    <section
      className="lt-card p-6 space-y-4"
      aria-label={t("Audit conclusion")}
    >
      <SectionLabel>{t("Audit conclusion")}</SectionLabel>
      <AuditDecisionBadge
        decision={comparison.decision}
        reviewRequired={comparison.reviewRequired}
      />

      <details className="space-y-2">
        <summary className="cursor-pointer text-sm font-semibold">
          {t("Corrections and reviews")} ({issues.length})
        </summary>
        <dl className="space-y-2 text-sm text-lt-muted">
          <div>
            <dt className="inline">{t("Photo coverage")}: </dt>
            <dd className="inline">
              {t(
                comparison.captureCoverage === "VERIFIED"
                  ? "Confirmed by inspector"
                  : "Not confirmed",
              )}
            </dd>
          </div>
          <div>
            <dt className="inline">{t("Facing requirement")}: </dt>
            <dd className="inline">
              {t(
                comparison.compliancePolicy?.facingMode === "MINIMUM"
                  ? "Minimum count"
                  : "Exact count",
              )}
            </dd>
          </div>
          {Object.entries(comparison.metricResults ?? {}).map(
            ([key, metric]) => (
              <div key={key}>
                <dt className="inline">{t(metricLabels[key] ?? key)} </dt>
                <dd className="inline">
                  {metric.status === "NOT_APPLICABLE"
                    ? t("Not applicable")
                    : metric.score == null
                      ? t("Review required")
                      : `${metric.score.toFixed(1)}%`}{" "}
                  <span className="text-xs">
                    ({metric.evaluated}/{metric.total} {t("checks evaluated")})
                  </span>
                </dd>
              </div>
            ),
          )}
          <div>
            <dt className="inline">{t("Unauthorized facings:")} </dt>
            <dd className="inline">{comparison.unauthorizedFacings ?? 0}</dd>
          </div>
        </dl>
        {issues.map((rule) => (
          <div
            key={rule.ruleId}
            className={`rounded-xl border p-3 text-xs ${rule.status === "FAIL" ? "border-red-200 bg-red-50 text-red-900" : "border-amber-200 bg-amber-50 text-amber-900"}`}
          >
            <p className="font-semibold">
              {t(ruleLabels[rule.ruleType] ?? rule.ruleType)} ·{" "}
              {t(rule.status === "FAIL" ? "Non-compliant" : "Review required")}
            </p>
            <p className="mt-1">{t(rule.reason)}</p>
            {rule.expectedValue != null && (
              <p className="mt-1">
                {t("Expected / observed:")} {rule.expectedValue} /{" "}
                {rule.observedValue ?? "—"}
              </p>
            )}
            {!!rule.objectIds?.length && (
              <button
                type="button"
                className="mt-2 font-semibold underline"
                onClick={() => onSelectObject(rule.objectIds[0])}
              >
                {t("Show evidence on image")}
              </button>
            )}
          </div>
        ))}
      </details>
    </section>
  );
}
