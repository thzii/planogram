import axiosClient from './axiosClient';

export interface ProductReferenceImage {
  referenceImageId: string | null;
  imageUrl: string;
}

export interface ProductResponse {
  productId: string;
  skuCode: string;
  itemCode: string | null;
  productName: string;
  brandId: string;
  brandName: string;
  categoryId: string;
  categoryName: string;
  subCategoryId: string | null;
  subCategoryName: string | null;
  referenceImageUrl: string | null;
  referenceImages: ProductReferenceImage[];
  isActive: boolean;
}

export interface CreateProductRequest {
  skuCode?: string;
  itemCode?: string;
  productName: string;
  brandId: string;
  categoryId: string;
  subCategoryId?: string;
  referenceImageUrls: string[];
  isActive: boolean;
}

export const getProducts = async (): Promise<ProductResponse[]> => {
  const response = await axiosClient.get<ProductResponse[]>('/products');
  return response.data;
};

export const createProduct = async (
  request: CreateProductRequest,
): Promise<ProductResponse> => {
  const response = await axiosClient.post<ProductResponse>('/products', request);
  return response.data;
};
