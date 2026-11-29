import SectionLabel from "../../../components/SectionLabel";
import { t } from "../../../i18n/core";

import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Omit<
  Pick<
    ReturnType<typeof useInspectionPresentation>,
    | "session"
    | "compliance"
    | "auditComparison"
    | "facingComparison"
    | "blockComparison"
    | "legacyComparison"
    | "valueOrUnavailable"
    | "percentOrUnavailable"
  >,
  "session"
> & {
  session: NonNullable<ReturnType<typeof useInspectionPresentation>["session"]>;
};
export default function InspectionScores({
  session,
  compliance,
  auditComparison,
  facingComparison,
  blockComparison,
  legacyComparison,
  valueOrUnavailable,
  percentOrUnavailable,
}: Props) {
  return (
    <section className="lt-card p-6" aria-label={t("Score summary")}>
      <SectionLabel className="mb-4">
        {facingComparison
          ? t("Planogram compliance")
          : blockComparison
            ? t("Block Compliance")
            : legacyComparison
              ? t("Legacy Quantity / Presence")
              : t("Compliance")}
      </SectionLabel>
      <p className="text-center text-6xl font-semibold text-lt-text">
        {facingComparison ? (
          facingComparison.planogramComplianceScore == null ? (
            <span className="text-2xl">{t("Not scored")}</span>
          ) : (
            `${facingComparison.planogramComplianceScore.toFixed(1)}%`
          )
        ) : blockComparison?.blockComplianceScore != null ? (
          `${blockComparison.blockComplianceScore.toFixed(1)}%`
        ) : legacyComparison && session.totalComplianceScore != null ? (
          `${session.totalComplianceScore.toFixed(1)}%`
        ) : (
          <span className="text-2xl">{t("Unavailable")}</span>
        )}
      </p>
      {facingComparison?.planogramComplianceScore == null &&
        facingComparison && (
          <p className="mt-2 text-center text-sm text-amber-800">
            {t(
              auditComparison?.captureEvidence?.emptyShelfConfirmed &&
                (session.detectedObjects?.length ?? 0) > 0
                ? "The shelf was marked empty, but products were detected. Start a new analysis for this image."
                : auditComparison?.captureCoverage === "UNVERIFIED"
                  ? "Full-shelf confirmation required."
                  : "Insufficient recognition or shelf evidence.",
            )}
          </p>
        )}
      <p className="mt-3 text-sm text-lt-muted">
        {t("Recognized objects:")}{" "}
        {session.recognitionScore == null
          ? t("Unavailable")
          : `${session.recognitionScore.toFixed(1)}%`}
      </p>

      <details className="mt-4 text-xs text-lt-muted">
        <summary className="cursor-pointer font-medium">
          {t("Scoring details")}
        </summary>
        {facingComparison && (
          <div className="mt-3 space-y-2 text-sm text-lt-muted">
            <p>
              {t("Correct / expected facings:")}{" "}
              {valueOrUnavailable(facingComparison.correctFacings)} /{" "}
              {valueOrUnavailable(facingComparison.expectedFacings)}
            </p>
            <p>
              {t("Product presence:")}{" "}
              {percentOrUnavailable(facingComparison.presenceScore)}
            </p>
            <p>
              {t("Block placement:")}{" "}
              {percentOrUnavailable(facingComparison.blockComplianceScore)}
            </p>
            <p>
              {t("Evaluation coverage:")}{" "}
              {percentOrUnavailable(facingComparison.evaluationCoverage)}
            </p>
          </div>
        )}
        <p className="mt-3 text-sm text-lt-muted">
          {t("Quantity coverage:")}{" "}
          {percentOrUnavailable(compliance?.quantityScore)}
        </p>
        {(
          compliance?.evaluationLimitations ??
          compliance?.limitations ??
          []
        ).map((limitation, index) => (
          <p key={index} className="mt-2">
            {t(limitation)}
          </p>
        ))}
      </details>
    </section>
  );
}
