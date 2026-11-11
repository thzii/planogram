import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import type { PlanogramResponse } from "../../../api/planograms";
/** An abstract preview of the saved rows; each filled block maps to a real product. */
export default function PlanogramPreview({
  planogram,
}: {
  planogram: PlanogramResponse;
}) {
  useI18n();
  const rows = Math.min(4, Math.max(1, planogram.layout?.rows || 1));
  return (
    <div
      className="planogram-preview"
      aria-label={`${planogram.layout?.rows || 1} shelf layout preview`}
    >
      {Array.from({ length: rows }, (_, row) => {
        const products = planogram.products
          .filter((product) => (product.expectedRow || 1) === row + 1)
          .sort((a, b) => (a.expectedOrder || 0) - (b.expectedOrder || 0));
        return (
          <div className="preview-shelf" key={row}>
            <span>{(row + 1).toString().padStart(2, "0")}</span>
            <div>
              {products.length ? (
                products
                  .slice(0, 8)
                  .map((product) => (
                    <i
                      title={product.productName || product.productId}
                      key={product.planogramProductId || product.productId}
                    />
                  ))
              ) : (
                <em>{t("Empty shelf")}</em>
              )}
            </div>
          </div>
        );
      })}
    </div>
  );
}
