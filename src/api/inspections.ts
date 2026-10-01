import axiosClient from './axiosClient';

export interface AnalyzeRequest {
  planogramId: string;
  storeId?: string;
  originalImageUrl: string;
}

export const analyzeShelf = async (request: AnalyzeRequest): Promise<any> => {
  const response = await axiosClient.post('/inspections/analyze', request);
  return response.data;
};

export const getSessionStatus = async (sessionId: string): Promise<any> => {
  const response = await axiosClient.get(`/inspections/${sessionId}`);
  return response.data;
};
