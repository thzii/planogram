import axios from "axios";
import { apiErrorMessage } from "../../api/errors";
import {
  fetchProductImages,
  uploadProductImages,
  type ProductImageEmbeddingResponse,
  type ProductImageResponse,
  type ProductResponse,
} from "../../api/products";
import { t } from "../../i18n/core";

export const emptyForm = {
  skuCode: "",
  productName: "",
  brandId: "",
  categoryId: "",
  barcode: "",
  description: "",
  isActive: true,
};

export type EmbeddingMap = Record<string, ProductImageEmbeddingResponse[]>;

export const latestEmbedding = (
  items: ProductImageEmbeddingResponse[] | undefined,
) => items?.at(-1);

function containsUploadedFiles(
  previousImages: ProductImageResponse[],
  currentImages: ProductImageResponse[],
  files: File[],
): boolean {
  const previousIds = new Set(
    previousImages.map((image) => image.productImageId),
  );
  const newFileNames = currentImages
    .filter((image) => !previousIds.has(image.productImageId))
    .map((image) => image.originalFileName);

  return files.every((file) => {
    const index = newFileNames.indexOf(file.name);
    if (index < 0) return false;
    newFileNames.splice(index, 1);
    return true;
  });
}

export async function uploadImagesWithReconciliation(
  productId: string,
  files: File[],
  previousImages: ProductImageResponse[],
): Promise<boolean> {
  try {
    await uploadProductImages(productId, files);
    return false;
  } catch (uploadError) {
    try {
      const currentImages = await fetchProductImages(productId);
      if (containsUploadedFiles(previousImages, currentImages, files))
        return true;
    } catch {
      // Preserve the original upload error when reconciliation is unavailable.
    }
    throw uploadError;
  }
}

export function productToForm(product: ProductResponse) {
  return {
    skuCode: product.skuCode ?? "",
    productName: product.productName ?? "",
    brandId: product.brandId ?? "",
    categoryId: product.categoryId ?? "",
    barcode: product.barcode ?? "",
    description: product.description ?? "",
    isActive: product.isActive !== false,
  };
}

export function productSaveErrorMessage(
  error: unknown,
  operation: "create" | "update" = "update",
): string {
  if (axios.isAxiosError(error) && error.response?.status === 409) {
    return t("SKU Code already exists in your organization.");
  }
  if (axios.isAxiosError(error) && error.response?.status === 400) {
    return t(
      "Some Product fields are invalid. Check required fields and maximum lengths.",
    );
  }
  return apiErrorMessage(
    error,
    t("Failed to {value0} Product.", { value0: operation }),
  );
}

export type ProductFormState = typeof emptyForm;
