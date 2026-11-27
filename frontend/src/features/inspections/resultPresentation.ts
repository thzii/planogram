import type { SessionResultResponse } from "../../api/inspections";
import type { PlanogramResponse } from "../../api/planograms";
import type { ProductResponse } from "../../api/products";
import { t } from "../../i18n/core";

export const blockStatusColor = (status?: string | null) => {
  switch (status) {
    case "PERMITTED":
      return "#38bdf8";
    case "CORRECT":
      return "#39ff14";
    case "MISPLACED":
      return "#ffb000";
    case "MISSING":
      return "#ff375f";
    case "EXTRA":
      return "#ff2bd6";
    case "AMBIGUOUS":
      return "#38bdf8";
    case "UNAVAILABLE":
      return "#e2e8f0";
    case "UNKNOWN":
      return "#00e5ff";
    default:
      return "#00e5ff";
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
