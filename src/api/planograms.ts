import axiosClient from './axiosClient';
import type { Planogram, PlanogramProduct } from '../data/planograms';

export interface PlanogramLayoutResponse {
  rows: number | null;
  columns: number | null;
}

export interface PlanogramProductResponse {
  planogramProductId: string;
  productId: string;
  skuCode: string | null;
  itemCode: string | null;
  productName: string | null;
  brandId: string | null;
  brandName: string | null;
  categoryId: string | null;
  categoryName: string | null;
  subCategoryId: string | null;
  subCategoryName: string | null;
  referenceImageUrl: string | null;
  isActive: boolean | null;
  expectedQuantity: number | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedPosition: string | null;
}

export interface PlanogramResponse {
  planogramId: string;
  storeId: string | null;
  brandId: string | null;
  code: string | null;
  name: string;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string | null;
  validTo: string | null;
  status: string;
  createdBy: string | null;
  layout: PlanogramLayoutResponse | null;
  products: PlanogramProductResponse[] | null;
  competitorProducts: unknown[] | null;
  kpiRules: Record<string, unknown> | null;
  targetMetrics: Record<string, unknown> | null;
}

const normalizeDimension = (value: number | null | undefined): number => {
  if (typeof value !== 'number' || !Number.isInteger(value) || value <= 0) {
    return 0;
  }
  return value;
};

const mapPlanogramProduct = (dto: PlanogramProductResponse): PlanogramProduct => ({
  planogramProductId: dto.planogramProductId,
  productId: dto.productId,
  skuCode: dto.skuCode,
  productName: dto.productName,
  referenceImageUrl: dto.referenceImageUrl,
  expectedQuantity: dto.expectedQuantity,
  // Backend validates expectedRow/expectedOrder as positive values, so the
  // frontend domain intentionally keeps the same 1-based convention.
  row: dto.expectedRow,
  column: dto.expectedOrder,
});

export const mapPlanogramResponse = (dto: PlanogramResponse): Planogram => {
  const products = (dto.products ?? []).map(mapPlanogramProduct);
  const categories = [
    ...new Set(
      (dto.products ?? [])
        .map((product) => product.categoryName?.trim())
        .filter((category): category is string => Boolean(category)),
    ),
  ];

  return {
    id: dto.planogramId,
    name: dto.name,
    aisle: dto.zoneName?.trim() || null,
    category: categories.length > 0 ? categories.join(', ') : null,
    rows: normalizeDimension(dto.layout?.rows),
    columns: normalizeDimension(dto.layout?.columns),
    totalProducts: products.length,
    status: dto.status,
    products,
  };
};

export const fetchPlanograms = async (): Promise<Planogram[]> => {
  const response = await axiosClient.get<PlanogramResponse[]>('/planograms');
  return response.data.map(mapPlanogramResponse);
};

export const fetchPlanogram = async (id: string): Promise<Planogram> => {
  const response = await axiosClient.get<PlanogramResponse>(`/planograms/${id}`);
  return mapPlanogramResponse(response.data);
};
