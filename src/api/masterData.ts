import axiosClient from './axiosClient';

export interface BrandResponse {
  brandId: string;
  brandName: string;
  isActive: boolean;
}

export interface CategoryResponse {
  categoryId: string;
  categoryName: string;
  isActive: boolean;
}

export interface SubCategoryResponse {
  subCategoryId: string;
  categoryId: string;
  subCategoryName: string;
  isActive: boolean;
}

export const getBrands = async (): Promise<BrandResponse[]> => {
  const response = await axiosClient.get<BrandResponse[]>('/brands');
  return response.data;
};

export const getCategories = async (): Promise<CategoryResponse[]> => {
  const response = await axiosClient.get<CategoryResponse[]>('/categories');
  return response.data;
};

export const getSubCategories = async (
  categoryId: string,
): Promise<SubCategoryResponse[]> => {
  const response = await axiosClient.get<SubCategoryResponse[]>(
    `/categories/${categoryId}/subcategories`,
  );
  return response.data;
};
