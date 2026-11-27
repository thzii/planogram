import { Link } from "react-router-dom";
import SectionLabel from "../../../components/SectionLabel";
import { t } from "../../../i18n/core";
import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Pick<
  ReturnType<typeof useInspectionPresentation>,
  | "legacyComparison"
  | "unsupportedComparison"
  | "valueOrUnavailable"
  | "nameFor"
  | "planogram"
>;
export default function LegacyInspectionComparison({
  legacyComparison,
  unsupportedComparison,
  valueOrUnavailable,
  nameFor,
  planogram,
}: Props) {
  return (
    <div className="lt-card p-6">
      <SectionLabel className="mb-4">{t("Expected vs Actual")}</SectionLabel>
      {legacyComparison ? (
        <>
          <p className="text-sm text-lt-muted mb-4">
            {t("Recognized quantities only; placement is unavailable.")}
          </p>
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left text-lt-muted">
              <thead>
                <tr>
                  {[
                    "Product",
                    t("Expected quantity"),
                    t("Recognized quantity"),
                    "Missing",
                    "Extra",
                    t("Expected row / order"),
                    t("Observed rows / orders"),
                    t("Position text"),
                    t("Quantity / presence status"),
                  ].map((title) => (
                    <th key={title} className="p-2">
                      {t(title)}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {(legacyComparison.products ?? []).map((product) => (
                  <tr
                    key={product.productId}
                    className="border-t border-lt-border"
                  >
                    <td className="p-2">
                      {product.productName || nameFor(product.productId)}
                    </td>
                    <td className="p-2">
                      {valueOrUnavailable(product.expectedQuantity)}
                    </td>
                    <td className="p-2">{product.actualQuantity}</td>
                    <td className="p-2">
                      {valueOrUnavailable(product.missingQuantity)}
                    </td>
                    <td className="p-2">
                      {valueOrUnavailable(product.extraQuantity)}
                    </td>
                    <td className="p-2">
                      {valueOrUnavailable(product.expectedRow)} /{" "}
                      {valueOrUnavailable(product.expectedOrder)}
                    </td>
                    <td className="p-2">
                      {product.observedRows?.length
                        ? product.observedRows.join(", ")
                        : t("No recognized objects")}{" "}
                      /{" "}
                      {product.observedOrders?.length
                        ? product.observedOrders.join(", ")
                        : t("No recognized objects")}
                    </td>
                    <td className="p-2">
                      {product.expectedPosition || t("Unspecified")}
                    </td>
                    <td className="p-2">{t(product.status)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {!legacyComparison.products?.length && (
            <p className="text-sm text-lt-muted">
              {t("No expected or recognized products.")}
            </p>
          )}
        </>
      ) : unsupportedComparison ? (
        <p role="status" className="text-sm text-lt-muted">
          {t("Comparator version “")}
          {unsupportedComparison.modelVersion}
          {t(
            "” is not supported by this Results UI. The persisted result was not recalculated.",
          )}
        </p>
      ) : (
        <p className="text-sm text-lt-muted">{t("No compliance results.")}</p>
      )}
      {planogram && (
        <Link
          to={`/planograms/${planogram.planogramId}`}
          className="mt-4 block text-sm text-brand"
        >
          {t("View current planogram expectations")}
        </Link>
      )}
    </div>
  );
}
