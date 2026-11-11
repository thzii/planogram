import axiosClient from "./axiosClient";

export interface StoreResponse {
  storeId: string;
  storeCode: string | null;
  storeName: string | null;
  address: string | null;
  region: string | null;
  gpsLat: number | null;
  gpsLong: number | null;
  ownerName: string | null;
  ownerPhone: string | null;
  isActive: boolean | null;
}

export interface StoreRequest {
  storeCode: string | null;
  storeName: string;
  address: string | null;
  region: string | null;
  gpsLat: number | null;
  gpsLong: number | null;
  ownerName: string | null;
  ownerPhone: string | null;
  isActive: boolean;
}

export const fetchStores = async (
  signal?: AbortSignal,
): Promise<StoreResponse[]> => {
  const { data } = await axiosClient.get<StoreResponse[]>("/stores", {
    signal,
  });
  return data;
};

export const fetchStore = async (
  storeId: string,
  signal?: AbortSignal,
): Promise<StoreResponse> => {
  const { data } = await axiosClient.get<StoreResponse>(
    `/stores/${encodeURIComponent(storeId)}`,
    { signal },
  );
  return data;
};

export const createStore = async (
  request: StoreRequest,
): Promise<StoreResponse> => {
  const { data } = await axiosClient.post<StoreResponse>("/stores", request);
  return data;
};

export const updateStore = async (
  storeId: string,
  request: StoreRequest,
): Promise<StoreResponse> => {
  const { data } = await axiosClient.put<StoreResponse>(
    `/stores/${encodeURIComponent(storeId)}`,
    request,
  );
  return data;
};
