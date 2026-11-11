import { t } from "../../i18n/core";
import type { SessionResultResponse } from "../../api/inspections";
import type { PlanogramResponse } from "../../api/planograms";
import type { ProductResponse } from "../../api/products";

export const blockStatusColor = (status?: string | null) => {
  switch (status) {
    case "CORRECT":
      return "#059669";
    case "MISPLACED":
      return "#d97706";
    case "MISSING":
      return "#dc2626";
    case "EXTRA":
      return "#7c3aed";
    case "AMBIGUOUS":
      return "#0284c7";
    case "UNAVAILABLE":
      return "#71717a";
    case "UNKNOWN":
      return "#475569";
    default:
      return "#0F766E";
  }
};

export function resultLabels(
  session: SessionResultResponse | undefined,
  products: ProductResponse[],
  planogram: PlanogramResponse | null,
) {
  const snapshot = session?.inspectionSnapshot;
  const snapshotProducts = snapshot?.products ?? [];
  const nameFor = (productId: string | null) =>
    !productId || productId === "UNKNOWN"
      ? t("Unknown product")
      : snapshotProducts.find((p) => p.productId === productId)?.productName ||
        session?.complianceResult?.products?.find(
          (p) => p.productId === productId,
        )?.productName ||
        products.find((p) => p.productId === productId)?.productName ||
        planogram?.products.find((p) => p.productId === productId)
          ?.productName ||
        productId;
  const skuFor = (productId: string | null) =>
    !productId
      ? null
      : snapshotProducts.find((product) => product.productId === productId)
          ?.skuCode ||
        products.find((product) => product.productId === productId)?.skuCode ||
        planogram?.products.find((product) => product.productId === productId)
          ?.skuCode ||
        null;
  const issuesFor = (objectId: string) =>
    (session?.sessionKpiResults ?? []).flatMap((kpi) =>
      (kpi.violationDetail ?? []).filter(
        (issue) => issue.causedByObjectId === objectId,
      ),
    );

  return { nameFor, skuFor, issuesFor };
}
