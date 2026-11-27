import type {
  PlanogramRequest,
  PlanogramResponse,
} from "../../../api/planograms";
import {
  defaultCompliancePolicy,
  type CompliancePolicy,
} from "../../../api/planograms";
import type { ProductResponse } from "../../../api/products";
import type { StoreResponse } from "../../../api/stores";
import { t } from "../../../i18n/core";

export type ShelfBlock = {
  blockId: string;
  product: ProductResponse;
  expectedQuantity: string;
  expectedPosition: string;
  adjacentToNext?: boolean;
};

export type ShelfRow = {
  rowId: string;
  selectedProductId: string;
  blocks: ShelfBlock[];
};

export const newRow = (): ShelfRow => ({
  rowId: crypto.randomUUID(),
  selectedProductId: "",
  blocks: [],
});
const optionalText = (value: string) => value.trim() || null;
const quantity = (value: string): number => {
  const parsed = Number(value);
  if (
    value.trim() === "" ||
    !Number.isInteger(parsed) ||
    parsed <= 0 ||
    parsed > 2147483647
  ) {
    throw new Error(t("Expected facings must be a positive whole number."));
  }
  return parsed;
};

const responseProduct = (
  product: PlanogramResponse["products"][number],
): ProductResponse => ({
  ...product,
  itemCode: product.itemCode ?? null,
  subCategoryId: product.subCategoryId ?? null,
  subCategoryName: product.subCategoryName ?? null,
  barcode: product.barcode ?? null,
  description: product.description ?? null,
  thumbnailUrl: product.thumbnailUrl ?? null,
  thumbnailObjectKey: product.thumbnailObjectKey ?? null,
  referenceImages: product.referenceImages ?? [],
});

export const hydrateRows = (
  planogram: PlanogramResponse,
  catalog: ProductResponse[],
): ShelfRow[] => {
  const highestBlockRow = Math.max(
    0,
    ...planogram.products.map((product) => product.expectedRow ?? 0),
  );
  const rowCount = Math.max(1, planogram.layout?.rows ?? 0, highestBlockRow);
  const rows = Array.from({ length: rowCount }, () => newRow());
  [...planogram.products]
    .sort(
      (left, right) =>
        (left.expectedRow ?? 0) - (right.expectedRow ?? 0) ||
        (left.expectedOrder ?? 0) - (right.expectedOrder ?? 0),
    )
    .forEach((item) => {
      const rowIndex = (item.expectedRow ?? 1) - 1;
      if (!rows[rowIndex]) return;
      rows[rowIndex].blocks.push({
        blockId: item.planogramProductId || crypto.randomUUID(),
        product:
          catalog.find((product) => product.productId === item.productId) ??
          responseProduct(item),
        expectedQuantity: String(item.expectedQuantity ?? 1),
        expectedPosition: item.expectedPosition ?? "",
        adjacentToNext:
          planogram.compliancePolicy?.adjacencyRules.some(
            (rule) =>
              rule.row === item.expectedRow &&
              rule.leftOrder === item.expectedOrder,
          ) ?? false,
      });
    });
  return rows;
};

export type PlanogramInfo = {
  code: string;
  name: string;
  description: string;
  storeId: string;
  zoneCode: string;
  zoneName: string;
  validFrom: string;
  validTo: string;
};

export function buildPlanogramRequest(
  info: PlanogramInfo,
  status: PlanogramRequest["status"],
  rows: ShelfRow[],
  stores: StoreResponse[],
  source: PlanogramResponse | null,
  policy: CompliancePolicy = source?.compliancePolicy ??
    defaultCompliancePolicy(),
): PlanogramRequest {
  if (!info.code.trim() || !info.name.trim())
    throw new Error(t("Code and Name are required."));
  if (!info.validFrom) throw new Error(t("Valid from is required."));
  if (!stores.some((store) => store.storeId === info.storeId))
    throw new Error(t("Select an active Store available to this account."));
  if (info.validTo && info.validFrom > info.validTo)
    throw new Error(t("Valid from cannot be after Valid to."));
  const blocks = rows.flatMap((row, rowIndex) =>
    row.blocks.map((block, orderIndex) => ({
      productId: block.product.productId,
      expectedQuantity: quantity(block.expectedQuantity),
      expectedRow: rowIndex + 1,
      expectedOrder: orderIndex + 1,
      expectedPosition: optionalText(block.expectedPosition),
    })),
  );
  return {
    storeId: info.storeId,
    code: info.code.trim(),
    name: info.name.trim(),
    description: optionalText(info.description),
    zoneCode: optionalText(info.zoneCode),
    zoneName: optionalText(info.zoneName),
    validFrom: info.validFrom,
    validTo: optionalText(info.validTo),
    status,
    layout: {
      rows: rows.length,
      columns: Math.max(1, ...rows.map((row) => row.blocks.length)),
    },
    products: blocks,
    competitorProducts:
      source?.competitorProducts.map((item) => item.competitorProductId) ?? [],
    compliancePolicy: {
      ...policy,
      adjacencyRules: rows.flatMap((row, rowIndex) =>
        row.blocks.flatMap((block, index) =>
          block.adjacentToNext && index + 1 < row.blocks.length
            ? [
                {
                  row: rowIndex + 1,
                  leftOrder: index + 1,
                  rightOrder: index + 2,
                },
              ]
            : [],
        ),
      ),
    },
    kpiRules: source?.kpiRules ?? {},
    targetMetrics: source?.targetMetrics ?? {},
  };
}
