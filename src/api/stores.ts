import axiosClient from './axiosClient';

export interface StoreResponse {
  storeId: string;
  storeCode: string | null;
  storeName: string | null;
  storeType: string | null;
  address: string | null;
  region: string | null;
  gpsLat: number | null;
  gpsLong: number | null;
  ownerName: string | null;
  ownerPhone: string | null;
  isActive: boolean | null;
}

export const fetchStores = async (signal?: AbortSignal): Promise<StoreResponse[]> => {
  const { data } = await axiosClient.get<StoreResponse[]>('/stores', { signal });
  return data;
};
