import Disclosure from "../../../components/ui/Disclosure";
import { t } from "../../../i18n/core";

import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Omit<
  Pick<
    ReturnType<typeof useInspectionPresentation>,
    | "session"
    | "detections"
    | "compliance"
    | "blockComparison"
    | "legacyComparison"
    | "valueOrUnavailable"
  >,
  "session"
> & {
  session: NonNullable<ReturnType<typeof useInspectionPresentation>["session"]>;
};
export default function InspectionBlockSummary({
  session,
  detections,
  compliance,
  blockComparison,
  legacyComparison,
  valueOrUnavailable,
}: Props) {
  return (
    <Disclosure title="Counts" className="lt-card p-5">
      <p className="text-sm text-lt-muted mb-4">
        {t("Detected: ")}
        {detections.length}
      </p>
      {blockComparison ? (
        <div className="grid grid-cols-2 gap-2 text-sm text-lt-muted">
          <p>
            {t("Expected:")}{" "}
            {valueOrUnavailable(blockComparison.totalExpectedBlocks)}
          </p>
          <p>
            {t("Evaluatable:")}{" "}
            {valueOrUnavailable(blockComparison.totalEvaluatableExpectedBlocks)}
          </p>
          <p className="text-emerald-700">
            {t("Correct:")} {valueOrUnavailable(blockComparison.correctBlocks)}
          </p>
          <p className="text-red-700">
            {t("Missing:")} {valueOrUnavailable(blockComparison.missingBlocks)}
          </p>
          <p className="text-amber-700">
            {t("Misplaced:")}{" "}
            {valueOrUnavailable(blockComparison.misplacedBlocks)}
          </p>
          <p className="text-violet-700">
            {t("Extra: ")}
            {valueOrUnavailable(blockComparison.extraBlocks)}
          </p>
          <p className="text-sky-700">
            {t("Ambiguous:")}{" "}
            {valueOrUnavailable(blockComparison.ambiguousBlocks)}
          </p>
          <p>
            {t("Unevaluable:")}{" "}
            {valueOrUnavailable(blockComparison.unevaluableBlocks)}
          </p>
          <p>
            {t("Unknown objects:")}{" "}
            {valueOrUnavailable(blockComparison.unknownObjects)}
          </p>
          <p>
            {t("Observed blocks:")}{" "}
            {valueOrUnavailable(blockComparison.totalObservedBlocks)}
          </p>
        </div>
      ) : (
        <>
          <p className="text-sm text-lt-muted">
            {t("Missing products:")}{" "}
            {valueOrUnavailable(legacyComparison?.missingProductCount)}
          </p>
          <p className="text-sm text-lt-muted">
            {t("Missing units:")}{" "}
            {valueOrUnavailable(legacyComparison?.missingUnits)}
          </p>
          <p className="text-sm text-lt-muted">
            {t("Extra units:")}{" "}
            {valueOrUnavailable(legacyComparison?.extraUnits)}
          </p>
          <p className="text-sm text-lt-muted">
            {t("Misplaced:")}{" "}
            {valueOrUnavailable(legacyComparison?.misplacedCount)}
          </p>
          <p className="text-sm text-lt-muted">
            {t("Unknown:")} {valueOrUnavailable(legacyComparison?.unknownCount)}
          </p>
        </>
      )}
      {(compliance ? (session.sessionKpiResults ?? []) : []).map(
        (kpi, index) => (
          <div
            key={index}
            className="border-t border-lt-border py-3 text-sm text-lt-muted"
          >
            <p>
              {kpi.kpiType}: {valueOrUnavailable(kpi.score)}
            </p>
            <p>
              {t("Reported violations:")}{" "}
              {valueOrUnavailable(kpi.violationCount)}
            </p>
            {(kpi.violationDetail ?? []).map((issue, issueIndex) => (
              <p key={issueIndex} className="mt-2">
                {issue.issueType}: {issue.issueDescription}
              </p>
            ))}
          </div>
        ),
      )}
    </Disclosure>
  );
}
