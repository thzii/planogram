import axiosClient from './axiosClient';

export interface AnalyzeRequest {
  planogramId: string;
  storeId?: string;
  originalImageUrl: string;
}

export interface AnalyzeResponse {
  sessionId: string;
  status: string;
  message?: string | null;
}

export interface BoundingBox {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface DetectedObject {
  objectID: string;
  productID: string;
  objectType: string;
  // Both values are 1-based. detectedOrder is left-to-right order, not a
  // calibrated physical grid column.
  detectedRowIndex: number | null;
  detectedOrder: number | null;
  bboxX: number;
  bboxY: number;
  bboxW: number;
  bboxH: number;
  confidenceScore: number;
}

export interface ViolationDetail {
  issueType: string;
  issueDescription: string;
  causedByObjectId?: string;
}

export interface SessionKpiResult {
  kpiType: string;
  score: number;
  violationCount: number;
  violationDetail: ViolationDetail[];
}

export interface PlanogramComparisonResult {
  comparisonID: string;
  detectionID: string | null;
  status: 'CORRECT' | 'MISPLACED' | 'MISSING' | 'UNKNOWN';
  productID: string | null;
  expectedRow: number | null;
  expectedOrder: number | null;
  expectedQuantity: number | null;
  detectedRow: number | null;
  detectedOrder: number | null;
  bboxX: number | null;
  bboxY: number | null;
  bboxW: number | null;
  bboxH: number | null;
  confidenceScore: number | null;
}

export interface SessionResultResponse {
  sessionId: string;
  status: string;
  errorMessage: string | null;
  planogramId: string | null;
  originalImageUrl: string | null;
  resultImageUrl: string | null;
  createdAt: string | null;
  totalComplianceScore: number | null;
  complianceGrade: string | null;
  detectedObjects: DetectedObject[] | null;
  comparisonResults: PlanogramComparisonResult[] | null;
  sessionKpiResults: SessionKpiResult[] | null;
  totalExpected: number | null;
  totalDetected: number | null;
  correctCount: number | null;
  missingCount: number | null;
  misplacedCount: number | null;
  unknownCount: number | null;
}

export const analyzeShelf = async (request: AnalyzeRequest): Promise<AnalyzeResponse> => {
  const response = await axiosClient.post<AnalyzeResponse>('/inspections/analyze', request);
  return response.data;
};

export const getSessionStatus = async (sessionId: string): Promise<SessionResultResponse> => {
  const response = await axiosClient.get<SessionResultResponse>(`/inspections/${sessionId}`);
  return response.data;
};
