import axiosClient from "./axiosClient";

const IMAGE_READ_TIMEOUT_MS = 10_000;
const IMAGE_UPLOAD_TIMEOUT_MS = 20_000;

export interface ProductResponse {
  productId: string;
  skuCode: string | null;
  /** @deprecated Item_Code is not in the canonical schema. */
  itemCode: string | null;
  productName: string | null;
  brandId: string | null;
  brandName: string | null;
  categoryId: string | null;
  categoryName: string | null;
  barcode: string | null;
  description: string | null;
  thumbnailUrl: string | null;
  thumbnailObjectKey: string | null;
  /** @deprecated SubCategory is not in the canonical schema. */
  subCategoryId: string | null;
  /** @deprecated SubCategory is not in the canonical schema. */
  subCategoryName: string | null;
  /** @deprecated Compatibility alias of thumbnailUrl. */
  referenceImageUrl: string | null;
  referenceImages: ProductReferenceImageResponse[];
  isActive: boolean | null;
}

export interface ProductReferenceImageResponse {
  referenceImageId: string | null;
  imageUrl: string;
}

export interface ProductRequest {
  skuCode: string;
  productName: string;
  brandId: string | null;
  categoryId: string | null;
  barcode: string | null;
  description: string | null;
  isActive: boolean;
}

export interface BrandResponse {
  brandId: string;
  brandName: string;
  description: string | null;
  isActive: boolean | null;
}

export interface CategoryResponse {
  categoryId: string;
  categoryName: string;
  description: string | null;
  isActive: boolean | null;
}

export type ProductImageStatus =
  | "ACTIVE"
  | "INACTIVE"
  | "PROCESSING"
  | "FAILED";
export type ProductImageEmbeddingStatus =
  | "READY"
  | "PROCESSING"
  | "FAILED"
  | "INACTIVE";

export interface ProductImageResponse {
  productImageId: string;
  productId: string;
  imageUrl: string;
  objectKey: string;
  originalFileName: string | null;
  mimeType: string | null;
  fileSizeBytes: number | null;
  status: ProductImageStatus;
  thumbnail: boolean;
  createdAt: string;
  createdBy: string | null;
  updatedAt: string;
  updatedBy: string | null;
}

export interface ProductImageEmbeddingResponse {
  embeddingId: string;
  productImageId: string;
  modelName: string;
  modelVersion: string;
  embeddingType: string;
  vectorDimension: number;
  vectorRef: string | null;
  preprocessingVersion: string;
  status: ProductImageEmbeddingStatus;
  createdAt: string;
  createdBy: string | null;
}

export const fetchProducts = async (
  signal?: AbortSignal,
): Promise<ProductResponse[]> => {
  const response = await axiosClient.get<ProductResponse[]>("/products", {
    signal,
  });
  return response.data;
};

export const fetchProduct = async (
  productId: string,
  signal?: AbortSignal,
): Promise<ProductResponse> => {
  const response = await axiosClient.get<ProductResponse>(
    `/products/${productId}`,
    { signal },
  );
  return response.data;
};

export const createProduct = async (
  request: ProductRequest,
  signal?: AbortSignal,
): Promise<ProductResponse> => {
  const response = await axiosClient.post<ProductResponse>(
    "/products",
    request,
    { signal },
  );
  return response.data;
};

export const updateProduct = async (
  productId: string,
  request: ProductRequest,
  signal?: AbortSignal,
): Promise<ProductResponse> => {
  const response = await axiosClient.put<ProductResponse>(
    `/products/${encodeURIComponent(productId)}`,
    request,
    { signal },
  );
  return response.data;
};

export const deleteProduct = async (productId: string): Promise<void> => {
  await axiosClient.delete(`/products/${encodeURIComponent(productId)}`);
};

export const fetchBrands = async (
  signal?: AbortSignal,
): Promise<BrandResponse[]> => {
  const response = await axiosClient.get<BrandResponse[]>("/brands", {
    signal,
  });
  return response.data;
};

export const fetchCategories = async (
  signal?: AbortSignal,
): Promise<CategoryResponse[]> => {
  const response = await axiosClient.get<CategoryResponse[]>("/categories", {
    signal,
  });
  return response.data;
};

export const fetchProductImages = async (
  productId: string,
  signal?: AbortSignal,
): Promise<ProductImageResponse[]> => {
  const response = await axiosClient.get<ProductImageResponse[]>(
    `/products/${productId}/images`,
    {
      signal,
      timeout: IMAGE_READ_TIMEOUT_MS,
    },
  );
  return response.data;
};

export const uploadProductImages = async (
  productId: string,
  files: File[],
  signal?: AbortSignal,
): Promise<ProductImageResponse[]> => {
  const formData = new FormData();
  files.forEach((file) => formData.append("files", file));
  const response = await axiosClient.post<ProductImageResponse[]>(
    `/products/${productId}/images`,
    formData,
    {
      signal,
      timeout: IMAGE_UPLOAD_TIMEOUT_MS,
    },
  );
  return response.data;
};

export const disableProductImage = async (
  productId: string,
  imageId: string,
): Promise<ProductImageResponse> => {
  const response = await axiosClient.delete<ProductImageResponse>(
    `/products/${productId}/images/${imageId}`,
  );
  return response.data;
};

export const setProductThumbnail = async (
  productId: string,
  imageId: string,
): Promise<ProductImageResponse> => {
  const response = await axiosClient.put<ProductImageResponse>(
    `/products/${productId}/images/${imageId}/thumbnail`,
  );
  return response.data;
};

export const fetchProductImageEmbeddings = async (
  productId: string,
  imageId: string,
  signal?: AbortSignal,
): Promise<ProductImageEmbeddingResponse[]> => {
  const response = await axiosClient.get<ProductImageEmbeddingResponse[]>(
    `/products/${productId}/images/${imageId}/embeddings`,
    { signal, timeout: IMAGE_READ_TIMEOUT_MS },
  );
  return response.data;
};

export const retryProductImageEmbedding = async (
  productId: string,
  imageId: string,
  embeddingId: string,
): Promise<ProductImageEmbeddingResponse> => {
  const response = await axiosClient.post<ProductImageEmbeddingResponse>(
    `/products/${productId}/images/${imageId}/embeddings/${embeddingId}/retry`,
  );
  return response.data;
};
