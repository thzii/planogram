export interface CompliancePolicy {
  policyVersion: "relative-v1";
  facingMode: "EXACT" | "MINIMUM";
  allowedProductIds: string[];
  adjacencyRules: { row: number; leftOrder: number; rightOrder: number }[];
}
export const defaultCompliancePolicy = (): CompliancePolicy => ({
  policyVersion: "relative-v1",
  facingMode: "EXACT",
  allowedProductIds: [],
  adjacencyRules: [],
});

import { t } from "../i18n/core";
import axiosClient from "./axiosClient";
import type { ProductResponse } from "./products";

export interface PlanogramProductRequest {
  productId: string;
  expectedQuantity: number | null;
  expectedRow: number;
  expectedOrder: number;
  expectedPosition: string | null;
}

export interface PlanogramRequest {
  storeId: string;
  code: string;
  name: string;
  description: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string;
  validTo: string | null;
  status: "DRAFT" | "ACTIVE" | "INACTIVE" | "EXPIRED";
  layout: { rows: number; columns: number };
  products: PlanogramProductRequest[];
  competitorProducts?: string[];
  compliancePolicy?: CompliancePolicy;
  kpiRules?: Record<string, unknown>;
  targetMetrics?: Record<string, unknown>;
}

export const createPlanogram = async (
  request: PlanogramRequest,
  signal?: AbortSignal,
): Promise<string> => {
  const { data } = await axiosClient.post<unknown>("/planograms", request, {
    signal,
  });
  if (
    !data ||
    typeof data !== "object" ||
    !("planogramId" in data) ||
    typeof data.planogramId !== "string" ||
    !data.planogramId.trim()
  ) {
    throw new Error(
      t(
        "The server did not return a valid planogram identifier. Check the planogram list before retrying.",
      ),
    );
  }
  return data.planogramId;
};

export const updatePlanogram = async (
  id: string,
  request: PlanogramRequest,
  signal?: AbortSignal,
): Promise<PlanogramResponse> => {
  const { data } = await axiosClient.put<PlanogramResponse>(
    `/planograms/${encodeURIComponent(id)}`,
    request,
    { signal },
  );
  if (!data || data.planogramId !== id) {
    throw new Error(
      t(
        "The server did not confirm the updated Planogram. Reload it before retrying.",
      ),
    );
  }
  return data;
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
  description: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string | null;
  validTo: string | null;
  status: string;
  createdBy: string | null;
  createdAt: string | null;
  updatedBy: string | null;
  updatedAt: string | null;
  layout: { rows: number | null; columns: number | null } | null;
  products: PlanogramProductResponse[];
  competitorProducts: CompetitorProductResponse[];
  compliancePolicy?: CompliancePolicy;
  kpiRules: Record<string, unknown>;
  targetMetrics: Record<string, unknown>;
}

export type PlanogramStatus = "DRAFT" | "ACTIVE" | "INACTIVE" | "EXPIRED";

export interface PlanogramFilters {
  storeId?: string;
  status?: PlanogramStatus;
  search?: string;
}

export const fetchPlanograms = async (
  signal?: AbortSignal,
  filters: PlanogramFilters = {},
): Promise<PlanogramResponse[]> => {
  const response = await axiosClient.get<PlanogramResponse[]>("/planograms", {
    signal,
    params: {
      storeId: filters.storeId || undefined,
      status: filters.status || undefined,
      search: filters.search?.trim() || undefined,
    },
  });
  return response.data;
};

export const fetchPlanogram = async (
  id: string,
  signal?: AbortSignal,
): Promise<PlanogramResponse> => {
  const response = await axiosClient.get<PlanogramResponse>(
    `/planograms/${encodeURIComponent(id)}`,
    { signal },
  );
  return response.data;
};

export const duplicatePlanogram = async (
  id: string,
  code: string,
  name: string,
): Promise<PlanogramResponse> => {
  const { data } = await axiosClient.post<PlanogramResponse>(
    `/planograms/${encodeURIComponent(id)}/duplicate`,
    { code, name },
  );
  return data;
};

export const updatePlanogramStatus = async (
  id: string,
  status: PlanogramStatus,
): Promise<PlanogramResponse> => {
  const { data } = await axiosClient.patch<PlanogramResponse>(
    `/planograms/${encodeURIComponent(id)}/status`,
    { status },
  );
  return data;
};
