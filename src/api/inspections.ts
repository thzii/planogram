import axiosClient from './axiosClient';

export interface AnalyzeRequest {
  planogramId: string;
  storeId?: string;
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
  productID: string;
  objectType: string;
  detectedRowIndex: number;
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

export interface SessionResultResponse {
  sessionId: string;
  status: string;
  aiModelVersion: string;
  totalComplianceScore: number;
  complianceGrade: string;
  processingTimeMs: number;
  detectedObjects: DetectedObject[];
  sessionKpiResults: SessionKpiResult[];
}

export const analyzeShelf = async (request: AnalyzeRequest): Promise<any> => {
  const response = await axiosClient.post('/inspections/analyze', request);
  return response.data;
};

export const getSessionStatus = async (sessionId: string): Promise<SessionResultResponse> => {
  const response = await axiosClient.get(`/inspections/${sessionId}`);
  return response.data;
};
