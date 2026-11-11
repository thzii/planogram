import axiosClient from "./axiosClient";

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}
export interface PageQuery {
  page: number;
  size: number;
  search?: string;
  status?: string;
  storeId?: string;
  sort?: string;
}
export async function fetchPage<T>(
  path: string,
  query: PageQuery,
  signal?: AbortSignal,
) {
  const { data } = await axiosClient.get<PageResponse<T>>(`${path}/page`, {
    params: query,
    signal,
  });
  return data;
}
