import { useEffect, useState } from "react";
import type { PageQuery } from "../../../api/pagination";
import {
  fetchProductImageEmbeddings,
  fetchProductImages,
  type ProductResponse,
} from "../../../api/products";
import usePagedCollection from "../../../hooks/usePagedCollection";

export type RecognitionState = {
  status:
    | "READY"
    | "PROCESSING"
    | "FAILED"
    | "NEEDS_IMAGES"
    | "INACTIVE"
    | "UNKNOWN";
  ready: number;
  total: number;
};

async function loadRecognition(
  product: ProductResponse,
  signal: AbortSignal,
): Promise<RecognitionState> {
  if (product.isActive === false)
    return { status: "INACTIVE", ready: 0, total: 0 };
  try {
    const images = (await fetchProductImages(product.productId, signal)).filter(
      (image) => image.status === "ACTIVE",
    );
    if (!images.length) return { status: "NEEDS_IMAGES", ready: 0, total: 0 };
    const embeddings = await Promise.all(
      images.map((image) =>
        fetchProductImageEmbeddings(
          product.productId,
          image.productImageId,
          signal,
        ),
      ),
    );
    const statuses = embeddings.map((items) => items.at(-1)?.status);
    const ready = statuses.filter((status) => status === "READY").length;
    const status =
      ready > 0
        ? "READY"
        : statuses.some(
              (value) => value === "PROCESSING" || value === undefined,
            )
          ? "PROCESSING"
          : "FAILED";
    return { status, ready, total: images.length };
  } catch {
    return { status: "UNKNOWN", ready: 0, total: 0 };
  }
}

export default function useProducts(
  query: PageQuery,
  onPage: (page: number) => void,
) {
  const collection = usePagedCollection<ProductResponse>(
    "/products",
    query,
    onPage,
  );
  const [recognitionResult, setRecognition] = useState<{
    items: ProductResponse[];
    values: Record<string, RecognitionState>;
  } | null>(null);
  const recognition =
    !collection.loading && recognitionResult?.items === collection.items
      ? recognitionResult.values
      : {};
  useEffect(() => {
    const controller = new AbortController();
    if (collection.loading) return () => controller.abort();
    const load = async () => {
      for (
        let index = 0;
        index < collection.items.length && !controller.signal.aborted;
        index += 6
      ) {
        const batch = await Promise.all(
          collection.items
            .slice(index, index + 6)
            .map(
              async (product) =>
                [
                  product.productId,
                  await loadRecognition(product, controller.signal),
                ] as const,
            ),
        );
        if (!controller.signal.aborted)
          setRecognition((current) => ({
            items: collection.items,
            values: {
              ...(current?.items === collection.items ? current.values : {}),
              ...Object.fromEntries(batch),
            },
          }));
      }
    };
    void load();
    return () => controller.abort();
  }, [collection.items, collection.loading]);
  return { ...collection, products: collection.items, recognition };
}
