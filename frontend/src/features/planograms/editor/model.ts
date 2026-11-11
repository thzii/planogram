import { t } from "../../../i18n/core";
import type {
  PlanogramRequest,
  PlanogramResponse,
} from "../../../api/planograms";
import type { ProductResponse } from "../../../api/products";
import type { StoreResponse } from "../../../api/stores";

export type ShelfBlock = {
  blockId: string;
  product: ProductResponse;
  expectedQuantity: string;
  expectedPosition: string;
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
    parsed < 0 ||
    parsed > 2147483647
  ) {
    throw new Error(
      t("Expected quantity must be a whole number greater than or equal to 0."),
    );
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
    kpiRules: source?.kpiRules ?? {},
    targetMetrics: source?.targetMetrics ?? {},
  };
}
