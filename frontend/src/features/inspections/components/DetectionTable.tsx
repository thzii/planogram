import Button from "../../../components/ui/Button";
import Disclosure from "../../../components/ui/Disclosure";
import { t } from "../../../i18n/core";

import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Pick<
  ReturnType<typeof useInspectionPresentation>,
  "setSelectedDetection" | "detections" | "nameFor" | "valueOrUnavailable"
>;
export default function DetectionTable({
  setSelectedDetection,
  detections,
  nameFor,
  valueOrUnavailable,
}: Props) {
  return (
    <Disclosure title="Detections" className="lt-card p-5">
      {detections.length === 0 ? (
        <p className="text-sm text-lt-muted">{t("No detections returned.")}</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left text-lt-muted">
            <thead>
              <tr>
                <th className="p-2">{t("Product")}</th>
                <th className="p-2">{t("Detection confidence")}</th>
                <th className="p-2">{t("Similarity")}</th>
                <th className="p-2">{t("Observed row / order")}</th>
                <th className="p-2">{t("Classification")}</th>
              </tr>
            </thead>
            <tbody>
              {detections.map((d) => (
                <tr key={d.objectID} className="border-t border-lt-border">
                  <td className="p-2">
                    <Button onClick={() => setSelectedDetection(d.objectID)}>
                      {nameFor(d.productID)}
                    </Button>
                  </td>
                  <td className="p-2">
                    {d.confidenceScore == null
                      ? t("Unavailable")
                      : `${(d.confidenceScore * 100).toFixed(1)}%`}
                  </td>
                  <td className="p-2">
                    {d.recognitionSimilarity == null
                      ? t("Unavailable")
                      : d.recognitionSimilarity.toFixed(3)}
                  </td>
                  <td className="p-2">
                    {d.detectedRowIndex != null && d.detectedRowIndex > 0
                      ? d.detectedRowIndex
                      : t("Unavailable")}{" "}
                    / {valueOrUnavailable(d.detectedOrderIndex)}
                  </td>
                  <td className="p-2">
                    {t(d.complianceStatus || "Unavailable")}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Disclosure>
  );
}
