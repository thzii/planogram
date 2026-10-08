import axiosClient from './axiosClient';

export interface ProductResponse {
  productId: string;
  skuCode: string | null;
  itemCode: string | null;
  productName: string | null;
  brandId: string | null;
  brandName: string | null;
  categoryId: string | null;
  categoryName: string | null;
  subCategoryId: string | null;
  subCategoryName: string | null;
  referenceImageUrl: string | null;
  isActive: boolean | null;
}

export const fetchProducts = async (signal?: AbortSignal): Promise<ProductResponse[]> => {
  const response = await axiosClient.get<ProductResponse[]>('/products', { signal });
  return response.data;
};
