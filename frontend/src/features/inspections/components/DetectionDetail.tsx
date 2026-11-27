import SectionLabel from "../../../components/SectionLabel";
import Button from "../../../components/ui/Button";
import { t } from "../../../i18n/core";

import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Pick<
  ReturnType<typeof useInspectionPresentation>,
  | "setSelectedDetection"
  | "selected"
  | "nameFor"
  | "issuesFor"
  | "percentOrUnavailable"
>;
export default function DetectionDetail({
  setSelectedDetection,
  selected,
  nameFor,
  issuesFor,
  percentOrUnavailable,
}: Props) {
  if (!selected) return null;
  return (
    <div className="lt-card p-5">
      <div className="flex justify-between mb-4">
        <SectionLabel>{t("Product Detail")}</SectionLabel>
        <Button
          onClick={() => setSelectedDetection(null)}
          className="text-xs text-lt-muted"
        >
          {t("Close")}
        </Button>
      </div>
      <p className="text-lt-text">{nameFor(selected.productID)}</p>
      <p className="text-xs text-lt-muted mt-2">
        {t("Detection confidence")}:{" "}
        {percentOrUnavailable(
          selected.confidenceScore == null
            ? null
            : selected.confidenceScore * 100,
        )}
      </p>
      <p className="text-xs text-lt-muted mt-2">
        {t("Similarity")}:{" "}
        {selected.recognitionSimilarity == null
          ? t("Unavailable")
          : selected.recognitionSimilarity.toFixed(3)}
      </p>

      {issuesFor(selected.objectID).map((issue, index) => (
        <p key={index} className="text-sm text-lt-muted mt-3">
          {issue.issueType}: {issue.issueDescription}
        </p>
      ))}
    </div>
  );
}
