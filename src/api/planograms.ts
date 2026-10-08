import axiosClient from './axiosClient';
import type { ProductResponse } from './products';

export interface PlanogramProductRequest {
  productId: string;
  expectedQuantity: number | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedPosition: string | null;
}

export interface PlanogramRequest {
  storeId: string;
  brandId: string | null;
  code: string;
  name: string;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string | null;
  validTo: string | null;
  status: 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'EXPIRED';
  layout: { rows: number; columns: number };
  products: PlanogramProductRequest[];
  competitorProducts?: string[];
  kpiRules?: Record<string, unknown>;
  targetMetrics?: Record<string, unknown>;
}

export const createPlanogram = async (request: PlanogramRequest, signal?: AbortSignal): Promise<string> => {
  const { data } = await axiosClient.post<unknown>('/planograms', request, { signal });
  if (!data || typeof data !== 'object' || !('planogramId' in data) ||
      typeof data.planogramId !== 'string' || !data.planogramId.trim()) {
    throw new Error('The server did not return a valid planogram identifier. Check the planogram list before retrying.');
  }
  return data.planogramId;
};

export interface PlanogramProductResponse extends ProductResponse {
  planogramProductId: string;
  expectedQuantity: number | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedPosition: string | null;
}

export interface CompetitorProductResponse {
  competitorProductId: string;
  skuCode: string | null;
  itemCode: string | null;
  brandName: string | null;
  categoryName: string | null;
  subCategoryName: string | null;
  productName: string | null;
  referenceImageUrl: string | null;
  isActive: boolean | null;
  createdAt: string | null;
  updatedAt: string | null;
  assignedToOrganization: boolean | null;
}

// Keep the backend DTO names; expectedOrder is not a column coordinate.
export interface PlanogramResponse {
  planogramId: string;
  storeId: string;
  brandId: string | null;
  code: string;
  name: string;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string | null;
  validTo: string | null;
  status: string;
  createdBy: string | null;
  layout: { rows: number | null; columns: number | null } | null;
  products: PlanogramProductResponse[];
  competitorProducts: CompetitorProductResponse[];
  kpiRules: Record<string, unknown>;
  targetMetrics: Record<string, unknown>;
}

export const fetchPlanograms = async (signal?: AbortSignal): Promise<PlanogramResponse[]> => {
  const response = await axiosClient.get<PlanogramResponse[]>('/planograms', { signal });
  return response.data;
};

export const fetchPlanogram = async (id: string, signal?: AbortSignal): Promise<PlanogramResponse> => {
  const response = await axiosClient.get<PlanogramResponse>(`/planograms/${encodeURIComponent(id)}`, { signal });
  return response.data;
};
