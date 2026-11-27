import axiosClient from "./axiosClient";

export interface DashboardInspectionTrendPoint {
  date: string;
  inspectionCount: number;
}
export interface DashboardComplianceTrendPoint {
  date: string;
  averagePlanogramComplianceScore: number | null;
  eligibleSessionCount: number;
}
export interface DashboardRecentInspection {
  sessionId: string;
  createdAt: string | null;
  completedAt: string | null;
  status: "PENDING" | "PROCESSING" | "COMPLETED" | "FAILED";
  storeId: string | null;
  storeName: string | null;
  planogramId: string | null;
  planogramName: string | null;
  comparatorVersion: string | null;
  planogramComplianceScore: number | null;
  decision?: string | null;
  reviewRequired?: boolean;
}
export interface DashboardRecentStore {
  storeId: string;
  storeName: string | null;
  lastInspectionAt: string | null;
  inspectionCount: number;
}
export interface DashboardOverviewResponse {
  createdFrom: string;
  createdTo: string;
  timeZone: string;
  storeId: string | null;
  totalInspections: number;
  completedInspections: number;
  pendingInspections: number;
  processingInspections: number;
  failedInspections: number;
  averagePlanogramComplianceScore: number | null;
  eligiblePlanogramComplianceSessions: number;
  passedAudits?: number;
  nonCompliantAudits?: number;
  reviewRequiredAudits?: number;
  legacyCompletedSessions?: number;
  inspectionTrend: DashboardInspectionTrendPoint[];
  complianceTrend: DashboardComplianceTrendPoint[];
  recentInspections: DashboardRecentInspection[];
  recentStores: DashboardRecentStore[];
}
export interface DashboardOverviewQuery {
  createdFrom: string;
  createdTo: string;
  storeId?: string;
  timeZone: string;
}

export const fetchDashboardOverview = async (
  query: DashboardOverviewQuery,
  signal?: AbortSignal,
): Promise<DashboardOverviewResponse> => {
  const { data } = await axiosClient.get<DashboardOverviewResponse>(
    "/dashboard/overview",
    { params: query, signal },
  );
  return data;
};
