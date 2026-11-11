import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import {
  AlertTriangle,
  CheckCircle2,
  LoaderCircle,
  RotateCcw,
  Star,
  Trash2,
} from "lucide-react";
import type {
  ProductImageResponse,
  ProductImageEmbeddingResponse,
} from "../../../api/products";
import { latestEmbedding, type EmbeddingMap } from "../productForm";
import ProductImage from "./ProductImage";
import Button from "../../../components/ui/Button";

export default function ReferenceImages({
  images,
  embeddings,
  embeddingLoadErrors,
  inactive,
  thumbnailBusy,
  retrying,
  disablingImage,
  selectThumbnail,
  retry,
  disableImage,
}: {
  images: ProductImageResponse[];
  embeddings: EmbeddingMap;
  embeddingLoadErrors: Set<string>;
  inactive: boolean;
  thumbnailBusy: string | null;
  retrying: string | null;
  disablingImage: string | null;
  selectThumbnail: (image: ProductImageResponse) => Promise<void>;
  retry: (
    image: ProductImageResponse,
    embedding: ProductImageEmbeddingResponse,
  ) => Promise<void>;
  disableImage: (image: ProductImageResponse) => Promise<void>;
}) {
  useI18n();
  return (
    <div className="product-reference-collection">
      {images.map((image) => {
        const embedding = latestEmbedding(embeddings[image.productImageId]);
        const status = embeddingLoadErrors.has(image.productImageId)
          ? "UNAVAILABLE"
          : embedding?.status || "PROCESSING";
        return (
          <article
            key={image.productImageId}
            className={`product-reference-card ${image.status !== "ACTIVE" ? "opacity-60" : ""}`}
          >
            <div className="relative">
              <ProductImage
                src={image.imageUrl}
                alt={image.originalFileName || t("Product reference")}
                className="product-reference-image"
              />
              {image.thumbnail && (
                <span className="absolute top-2 right-2 inline-flex items-center gap-1 bg-brand text-white text-[10px] px-2 py-1 rounded-full">
                  <Star className="w-3 h-3" /> {t("Thumbnail")}
                </span>
              )}
            </div>
            <div className="p-4">
              <div className="flex items-center justify-between gap-2">
                <p className="min-w-0 flex-1 truncate text-sm font-medium text-lt-text">
                  {image.originalFileName || image.productImageId}
                </p>
                <span className="text-[9px] font-semibold tracking-wider text-lt-dim">
                  {t(image.status)}
                </span>
              </div>
              <div
                className={`mt-3 inline-flex items-center gap-1.5 text-xs font-semibold ${status === "READY" ? "text-green-700" : status === "FAILED" ? "text-red-600" : status === "INACTIVE" || status === "UNAVAILABLE" ? "text-lt-dim" : "text-amber-700"}`}
              >
                {status === "READY" ? (
                  <CheckCircle2 className="w-4 h-4" />
                ) : status === "FAILED" || status === "UNAVAILABLE" ? (
                  <AlertTriangle className="w-4 h-4" />
                ) : (
                  <LoaderCircle
                    className={`w-4 h-4 ${status === "PROCESSING" ? "animate-spin" : ""}`}
                  />
                )}
                {t(status)}
              </div>
              <div className="flex flex-wrap gap-2 mt-4">
                <Button
                  type="button"
                  disabled={
                    inactive ||
                    image.thumbnail ||
                    image.status !== "ACTIVE" ||
                    thumbnailBusy !== null
                  }
                  onClick={() => selectThumbnail(image)}
                  className="text-xs px-3 py-2 rounded-full border border-lt-border text-lt-text disabled:opacity-40"
                >
                  {thumbnailBusy === image.productImageId
                    ? t("Saving...")
                    : image.thumbnail
                      ? t("Current thumbnail")
                      : t("Set thumbnail")}
                </Button>
                {status === "FAILED" &&
                  embedding &&
                  image.status === "ACTIVE" && (
                    <Button
                      type="button"
                      disabled={inactive || retrying !== null}
                      onClick={() => retry(image, embedding)}
                      className="inline-flex items-center gap-1 text-xs px-3 py-2 rounded-full bg-red-50 text-red-700 disabled:opacity-40"
                    >
                      <RotateCcw className="w-3 h-3" />
                      {retrying === embedding.embeddingId
                        ? t("Retrying...")
                        : t("Retry embedding")}
                    </Button>
                  )}
                {image.status === "ACTIVE" && (
                  <Button
                    type="button"
                    disabled={disablingImage !== null}
                    onClick={() => disableImage(image)}
                    className="inline-flex items-center gap-1 text-xs px-3 py-2 rounded-full border border-red-200 text-red-700 disabled:opacity-40"
                  >
                    <Trash2 className="w-3 h-3" />
                    {disablingImage === image.productImageId
                      ? t("Disabling...")
                      : t("Disable image")}
                  </Button>
                )}
              </div>
            </div>
          </article>
        );
      })}
    </div>
  );
}
