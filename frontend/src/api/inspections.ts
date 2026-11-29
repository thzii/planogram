import axiosClient from "./axiosClient";
import type { ShelfGeometry } from "../features/inspections/shelves/geometry";

export interface AnalyzeRequest {
  shelfGeometry?: ShelfGeometry;
  fullShelfConfirmed?: boolean;
  planogramId: string;
  storeId: string;
  originalImageUrl: string;
}

export interface BoundingBox {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface DetectedObject {
  objectID: string;
  productID: string | null;
  objectType: string;
  detectedRowIndex: number | null;
  detectedOrderIndex: number | null;
  recognitionSimilarity: number | null;
  complianceStatus: string | null;
  bboxX: number;
  bboxY: number;
  bboxW: number;
  bboxH: number;
  confidenceScore: number | null;
}

export interface ViolationDetail {
  issueType: string;
  issueDescription: string;
  causedByObjectId?: string;
}

export interface SessionKpiResult {
  kpiType: string;
  score: number | null;
  violationCount: number | null;
  violationDetail: ViolationDetail[] | null;
}

export interface SessionResultResponse {
  sessionId: string;
  status: string;
  totalComplianceScore: number | null;
  complianceGrade: string | null;
  recognitionScore: number | null;
  complianceResult: ComplianceResult | null;
  failureReason: string | null;
  context: {
    orgID: string;
    userID: string;
    storeID: string;
    planogramID: string;
  } | null;
  mediaAsset: {
    originalImageUrl: string | null;
    resultImageUrl: string | null;
    fileSize: number | null;
    imageWidth: number | null;
    imageHeight: number | null;
    qualityWarnings: string[] | null;
  } | null;
  inspectionSnapshot: InspectionSnapshot | null;
  createdAt: string | null;
  completedAt: string | null;
  detectedObjects: DetectedObject[] | null;
  sessionKpiResults: SessionKpiResult[] | null;
}

export interface InspectionSnapshot {
  snapshotVersion: string;
  capturedAt: string | null;
  storeId: string;
  storeCode: string | null;
  storeName: string | null;
  planogramId: string;
  planogramCode: string | null;
  planogramName: string | null;
  planogramDescription: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  validFrom: string | null;
  validTo: string | null;
  planogramStatus: string | null;
  layout: { rows: number | null; columns: number | null } | null;
  products: InspectionProductBlockSnapshot[];
  competitorProductIds: string[];
  kpiRules: Record<string, unknown>;
  targetMetrics: Record<string, unknown>;
}

export interface InspectionProductBlockSnapshot {
  planogramProductId: string | null;
  productId: string;
  skuCode: string | null;
  productName: string | null;
  expectedQuantity: number | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedPosition: string | null;
}

export interface ProductCompliance {
  productId: string;
  productName: string | null;
  expectedQuantity: number | null;
  actualQuantity: number;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedPosition: string | null;
  observedRows: number[];
  observedOrders: number[];
  missingQuantity: number | null;
  extraQuantity: number | null;
  status: string;
  placementStatus: string;
}

export interface AuditRuleResult {
  ruleId: string;
  ruleType: string;
  status: "PASS" | "FAIL" | "UNKNOWN";
  required: boolean;
  severity: string;
  reason: string;
  expectedValue: number | null;
  observedValue: number | null;
  expectedBlockId: string | null;
  objectIds: string[];
}
export interface AuditMetric {
  status: string;
  score: number | null;
  passed: number;
  evaluated: number;
  total: number;
}
export interface ComplianceResult {
  decision?: "PASS" | "FAIL" | "REVIEW_REQUIRED";
  reviewRequired?: boolean;
  captureCoverage?: string;
  blockEvaluationCoverage?: number | null;
  unauthorizedFacings?: number;
  extraBlockFacings?: number;
  compliancePolicy?: import("./planograms").CompliancePolicy;
  captureEvidence?: {
    fullShelfConfirmed: boolean;
    emptyShelfConfirmed: boolean;
    source: string;
    confirmedBy: string;
    confirmedAt: string;
  };
  ruleResults?: AuditRuleResult[];
  metricResults?: Record<string, AuditMetric>;
  modelVersion: string;
  comparatorVersion?: string;
  scoreScope: string;
  blockComplianceStatus?: "AVAILABLE" | "PARTIAL" | "UNAVAILABLE";
  blockComplianceScore?: number | null;
  planogramComplianceScore?: number | null;
  planogramComplianceStatus?: "AVAILABLE" | "UNAVAILABLE";
  expectedFacings?: number | null;
  correctFacings?: number | null;
  evaluationCoverage?: number | null;
  presenceScore?: number | null;
  totalExpectedBlocks?: number;
  totalObservedBlocks?: number;
  totalEvaluatableExpectedBlocks?: number;
  correctBlocks?: number;
  missingBlocks?: number;
  misplacedBlocks?: number;
  extraBlocks?: number;
  unknownObjects?: number;
  ambiguousBlocks?: number;
  unevaluableBlocks?: number;
  quantityScore: number | null;
  expectedUnits: number | null;
  matchedUnits: number | null;
  missingUnits: number | null;
  extraUnits: number;
  unknownCount: number;
  missingProductCount: number | null;
  misplacedCount: number | null;
  rowInferenceMethod: string;
  orderInferenceMethod: string;
  limitations: string[];
  evaluationLimitations?: string[];
  products: ProductCompliance[];
  expectedBlocks?: ExpectedBlockResult[];
  observedBlocks?: ObservedBlockResult[];
  matchedBlocks?: MatchedBlockResult[];
}

export interface ExpectedBlockResult {
  expectedBlockId: string;
  planogramProductId: string | null;
  productId: string;
  productName: string | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedQuantity: number | null;
  expectedPosition: string | null;
  status: string;
  matchedObservedBlockId: string | null;
  reason: string | null;
  evaluable: boolean;
}

export interface ObservedBlockResult {
  observedBlockId: string;
  productId: string | null;
  observedRow: number | null;
  inferredGroupIndex: number;
  observedOrder: number;
  actualQuantity: number;
  objectIds: string[];
  boundingBoxes: BoundingBox[];
  status: string;
  matchedExpectedBlockId: string | null;
  reason: string | null;
}

export interface MatchedBlockResult {
  expectedBlockId: string;
  observedBlockId: string;
  productId: string;
  expectedRow: number;
  expectedOrder: number;
  observedRow: number | null;
  observedOrder: number;
  status: string;
  reason: string | null;
}

export interface AnalyzeResponse {
  id: string;
  sessionId: string;
  status: string;
  message: string;
}

export type InspectionStatus =
  | "PENDING"
  | "PROCESSING"
  | "COMPLETED"
  | "FAILED";

export interface InspectionHistoryItem {
  sessionId: string;
  createdAt: string | null;
  completedAt: string | null;
  storeId: string | null;
  storeName: string | null;
  planogramId: string | null;
  planogramName: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  status: InspectionStatus;
  snapshotVersion: string | null;
  complianceModelVersion: string | null;
  comparatorVersion: string | null;
  blockComplianceScore: number | null;
  planogramComplianceScore?: number | null;
  decision?: string | null;
  reviewRequired?: boolean;
  quantityScore: number | null;
  failureReason: string | null;
}

export interface InspectionHistoryPage {
  content: InspectionHistoryItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface InspectionHistoryFilters {
  page?: number;
  size?: number;
  storeId?: string;
  planogramId?: string;
  status?: InspectionStatus;
  createdFrom?: string;
  createdTo?: string;
}

// Submitted metadata is local context, not extra backend response fields.
export interface AnalysisInput {
  planogramId: string;
  imageUrl: string;
  storeId?: string;
  sessionId?: string;
}

export const saveSessionInput = (sessionId: string, input: AnalysisInput) => {
  sessionStorage.setItem(
    `analysisSession:${sessionId}`,
    JSON.stringify({ ...input, sessionId }),
  );
};

export const readSessionInput = (sessionId: string): AnalysisInput | null => {
  try {
    const raw =
      sessionStorage.getItem(`analysisSession:${sessionId}`) ||
      localStorage.getItem("analysisData");
    const input: AnalysisInput | null = raw ? JSON.parse(raw) : null;
    return input?.sessionId === sessionId &&
      typeof input.planogramId === "string" &&
      typeof input.imageUrl === "string"
      ? input
      : null;
  } catch {
    return null;
  }
};

export const analyzeShelf = async (
  request: AnalyzeRequest,
): Promise<AnalyzeResponse> => {
  const response = await axiosClient.post<AnalyzeResponse>(
    "/inspections/analyze",
    request,
  );
  return response.data;
};

export const getSessionStatus = async (
  sessionId: string,
  signal?: AbortSignal,
): Promise<SessionResultResponse> => {
  const response = await axiosClient.get<SessionResultResponse>(
    `/inspections/${encodeURIComponent(sessionId)}`,
    { signal },
  );
  return response.data;
};

export const fetchInspectionHistory = async (
  filters: InspectionHistoryFilters,
  signal?: AbortSignal,
): Promise<InspectionHistoryPage> => {
  const response = await axiosClient.get<InspectionHistoryPage>(
    "/inspections",
    {
      params: filters,
      signal,
    },
  );
  return response.data;
};
