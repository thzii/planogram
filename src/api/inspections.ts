import axiosClient from './axiosClient';

export interface AnalyzeRequest {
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
  context: { orgID: string; userID: string; storeID: string; planogramID: string } | null;
  mediaAsset: { originalImageUrl: string | null; resultImageUrl: string | null; fileSize: number | null;
    imageWidth: number | null; imageHeight: number | null; qualityWarnings: string[] | null } | null;
  createdAt: string | null;
  completedAt: string | null;
  detectedObjects: DetectedObject[] | null;
  sessionKpiResults: SessionKpiResult[] | null;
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

export interface ComplianceResult {
  modelVersion: string;
  scoreScope: string;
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
  products: ProductCompliance[];
}

export interface AnalyzeResponse {
  id: string;
  sessionId: string;
  status: string;
  message: string;
}

// Submitted metadata is local context, not extra backend response fields.
export interface AnalysisInput {
  planogramId: string;
  imageUrl: string;
  storeId?: string;
  sessionId?: string;
}

export const saveSessionInput = (sessionId: string, input: AnalysisInput) => {
  sessionStorage.setItem(`analysisSession:${sessionId}`, JSON.stringify({ ...input, sessionId }));
};

export const readSessionInput = (sessionId: string): AnalysisInput | null => {
  try {
    const raw = sessionStorage.getItem(`analysisSession:${sessionId}`) || localStorage.getItem('analysisData');
    const input: AnalysisInput | null = raw ? JSON.parse(raw) : null;
    return input?.sessionId === sessionId && typeof input.planogramId === 'string' &&
      typeof input.imageUrl === 'string' ? input : null;
  } catch {
    return null;
  }
};

export const analyzeShelf = async (request: AnalyzeRequest): Promise<AnalyzeResponse> => {
  const response = await axiosClient.post<AnalyzeResponse>('/inspections/analyze', request);
  return response.data;
};

export const getSessionStatus = async (sessionId: string, signal?: AbortSignal): Promise<SessionResultResponse> => {
  const response = await axiosClient.get<SessionResultResponse>(`/inspections/${encodeURIComponent(sessionId)}`, { signal });
  return response.data;
};
