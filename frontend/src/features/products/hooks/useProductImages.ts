import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ChangeEvent,
  type Dispatch,
  type RefObject,
  type SetStateAction,
} from "react";
import { apiErrorMessage } from "../../../api/errors";
import {
  disableProductImage,
  fetchProduct,
  fetchProductImageEmbeddings,
  fetchProductImages,
  retryProductImageEmbedding,
  setProductThumbnail,
  type ProductImageEmbeddingResponse,
  type ProductImageResponse,
  type ProductResponse,
} from "../../../api/products";
import { useFeedback } from "../../../components/feedback/feedbackContext";
import { t } from "../../../i18n/core";
import {
  latestEmbedding,
  productToForm,
  uploadImagesWithReconciliation,
  type EmbeddingMap,
  type ProductFormState,
} from "../productForm";

const MAX_IMAGE_BYTES = 20 * 1024 * 1024;
const supportedImageTypes = new Set([
  "image/png",
  "image/jpeg",
  "image/gif",
  "image/bmp",
]);
type Options = {
  product: ProductResponse | null;
  setProduct: Dispatch<SetStateAction<ProductResponse | null>>;
  setForm: Dispatch<SetStateAction<ProductFormState>>;
  mounted: RefObject<boolean>;
  setSuccess: Dispatch<SetStateAction<string | null>>;
};
export default function useProductImages({
  product,
  setProduct,
  setForm,
  mounted,
  setSuccess,
}: Options) {
  const { confirm } = useFeedback();
  const [images, setImages] = useState<ProductImageResponse[]>([]);
  const [embeddings, setEmbeddings] = useState<EmbeddingMap>({});
  const [embeddingLoadErrors, setEmbeddingLoadErrors] = useState<Set<string>>(
    new Set(),
  );
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [uploading, setUploading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [thumbnailBusy, setThumbnailBusy] = useState<string | null>(null);
  const [retrying, setRetrying] = useState<string | null>(null);
  const [disablingImage, setDisablingImage] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const previewUrls = useMemo(
    () => selectedFiles.map((file) => URL.createObjectURL(file)),
    [selectedFiles],
  );
  useEffect(
    () => () => previewUrls.forEach((url) => URL.revokeObjectURL(url)),
    [previewUrls],
  );

  const refreshImages = useCallback(
    async (productId: string, signal?: AbortSignal) => {
      const nextImages = await fetchProductImages(productId, signal);
      if (signal?.aborted || !mounted.current) return;

      // Render persisted images immediately. A failed embedding-status request must not
      // hide images that were already uploaded successfully.
      setImages(nextImages);
      const results = await Promise.allSettled(
        nextImages.map((image) =>
          fetchProductImageEmbeddings(productId, image.productImageId, signal),
        ),
      );
      if (signal?.aborted || !mounted.current) return;

      const failedImageIds = new Set(
        nextImages
          .filter((_, index) => results[index].status === "rejected")
          .map((image) => image.productImageId),
      );
      setEmbeddings((previous) => {
        const nextEmbeddings: EmbeddingMap = {};
        nextImages.forEach((image, index) => {
          const result = results[index];
          if (result.status === "fulfilled") {
            nextEmbeddings[image.productImageId] = result.value;
          } else {
            nextEmbeddings[image.productImageId] =
              previous[image.productImageId] ?? [];
          }
        });
        return nextEmbeddings;
      });
      setEmbeddingLoadErrors(failedImageIds);
    },
    [mounted],
  );

  const activeImages = images.filter((image) => image.status === "ACTIVE");
  const activeStatuses = activeImages.map(
    (image) => latestEmbedding(embeddings[image.productImageId])?.status,
  );
  const readyCount = activeStatuses.filter(
    (status) => status === "READY",
  ).length;
  const failedCount = activeStatuses.filter(
    (status) => status === "FAILED",
  ).length;
  const unavailableCount = activeImages.filter((image) =>
    embeddingLoadErrors.has(image.productImageId),
  ).length;
  const hasProcessing = activeImages.some((image) => {
    const status = latestEmbedding(embeddings[image.productImageId])?.status;
    return (
      status === "PROCESSING" ||
      (status === undefined && !embeddingLoadErrors.has(image.productImageId))
    );
  });
  const embeddingProgress =
    activeImages.length === 0
      ? 0
      : Math.round((readyCount / activeImages.length) * 100);

  useEffect(() => {
    if (!product || !hasProcessing) return;
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      setRefreshing(true);
      refreshImages(product.productId, controller.signal)
        .catch((err) => {
          if (!controller.signal.aborted)
            setUploadError(
              apiErrorMessage(err, t("Failed to refresh embedding status.")),
            );
        })
        .finally(() => {
          if (!controller.signal.aborted) setRefreshing(false);
        });
    }, 2500);
    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [product, hasProcessing, embeddings, refreshImages]);

  const recognitionLabel = useMemo(() => {
    if (product?.isActive === false)
      return t("Product inactive — recognition disabled");
    if (activeImages.length === 0) return t("Reference images required");
    if (readyCount === activeImages.length) return t("Ready for recognition");
    if (hasProcessing)
      return t("Generating embeddings ({value0}/{value1})", {
        value0: readyCount,
        value1: activeImages.length,
      });
    if (unavailableCount > 0)
      return t("Embedding status unavailable ({value0})", {
        value0: unavailableCount,
      });
    if (readyCount > 0)
      return t("Partially ready ({value0}/{value1})", {
        value0: readyCount,
        value1: activeImages.length,
      });
    return t("Embedding failed");
  }, [
    activeImages.length,
    hasProcessing,
    product?.isActive,
    readyCount,
    unavailableCount,
  ]);

  const chooseFiles = (event: ChangeEvent<HTMLInputElement>) => {
    setUploadError(null);
    const files = Array.from(event.target.files ?? []);
    event.target.value = "";
    if (files.length === 0) return;
    const unsupported = files.find(
      (file) => !supportedImageTypes.has(file.type),
    );
    if (unsupported)
      return setUploadError(
        `${unsupported.name} is not a supported PNG, JPEG, GIF, or BMP image.`,
      );
    const oversized = files.find(
      (file) => file.size <= 0 || file.size > MAX_IMAGE_BYTES,
    );
    if (oversized)
      return setUploadError(
        `${oversized.name} must be larger than 0 bytes and no more than 20 MiB.`,
      );
    setSelectedFiles(files);
  };

  const upload = async () => {
    if (
      !product ||
      product.isActive === false ||
      selectedFiles.length === 0 ||
      uploading
    )
      return;
    setUploading(true);
    setUploadError(null);
    setSuccess(null);
    try {
      const responseRecovered = await uploadImagesWithReconciliation(
        product.productId,
        selectedFiles,
        images,
      );
      if (!mounted.current) return;
      setSelectedFiles([]);
      try {
        await refreshImages(product.productId);
        if (mounted.current) {
          setSuccess(
            responseRecovered
              ? t(
                  "Images were saved. The upload response was interrupted, so RetailVision verified them from the server.",
                )
              : t(
                  "Reference images uploaded. Embeddings are being generated by the AI worker.",
                ),
          );
        }
      } catch (err) {
        if (mounted.current) {
          setUploadError(
            apiErrorMessage(
              err,
              t(
                "Images were uploaded, but embedding status could not be loaded. Reload this page to check progress.",
              ),
            ),
          );
          setSuccess(t("Reference images uploaded successfully."));
        }
      }
    } catch (err) {
      if (mounted.current) {
        setUploadError(
          apiErrorMessage(
            err,
            t(
              "Image upload failed and no matching images were found on the server. Your selected files were kept so you can retry.",
            ),
          ),
        );
      }
    } finally {
      if (mounted.current) setUploading(false);
    }
  };

  const selectThumbnail = async (image: ProductImageResponse) => {
    if (
      !product ||
      product.isActive === false ||
      image.thumbnail ||
      thumbnailBusy
    )
      return;
    setThumbnailBusy(image.productImageId);
    setUploadError(null);
    try {
      await setProductThumbnail(product.productId, image.productImageId);
      const [, refreshedProduct] = await Promise.all([
        refreshImages(product.productId),
        fetchProduct(product.productId),
      ]);
      if (mounted.current) setProduct(refreshedProduct);
      if (mounted.current) setSuccess(t("Thumbnail updated."));
    } catch (err) {
      if (mounted.current)
        setUploadError(apiErrorMessage(err, t("Failed to update thumbnail.")));
    } finally {
      if (mounted.current) setThumbnailBusy(null);
    }
  };

  const disableImage = async (image: ProductImageResponse) => {
    if (!product || image.status !== "ACTIVE" || disablingImage) return;
    if (
      !(await confirm({
        title: t("Disable reference image?"),
        description: `${image.originalFileName || t("This image")} will no longer be used for recognition. Its source file will be retained.`,
        confirmLabel: t("Disable image"),
        danger: true,
      }))
    )
      return;
    setDisablingImage(image.productImageId);
    setUploadError(null);
    setSuccess(null);
    try {
      await disableProductImage(product.productId, image.productImageId);
      const [, refreshedProduct] = await Promise.all([
        refreshImages(product.productId),
        fetchProduct(product.productId),
      ]);
      if (!mounted.current) return;
      setProduct(refreshedProduct);
      setForm(productToForm(refreshedProduct));
      setSuccess(
        t(
          "Reference image disabled. The source object was retained and inactive embeddings are excluded from recognition.",
        ),
      );
    } catch (err) {
      if (mounted.current)
        setUploadError(
          apiErrorMessage(err, t("Failed to disable reference image.")),
        );
    } finally {
      if (mounted.current) setDisablingImage(null);
    }
  };

  const retry = async (
    image: ProductImageResponse,
    embedding: ProductImageEmbeddingResponse,
  ) => {
    if (!product || retrying) return;
    setRetrying(embedding.embeddingId);
    setUploadError(null);
    try {
      await retryProductImageEmbedding(
        product.productId,
        image.productImageId,
        embedding.embeddingId,
      );
      await refreshImages(product.productId);
      if (mounted.current)
        setSuccess(
          t("Embedding retry queued for {value0}.", {
            value0: image.originalFileName || "reference image",
          }),
        );
    } catch (err) {
      if (mounted.current)
        setUploadError(apiErrorMessage(err, t("Failed to retry embedding.")));
    } finally {
      if (mounted.current) setRetrying(null);
    }
  };

  return {
    images,
    embeddings,
    embeddingLoadErrors,
    selectedFiles,
    setSelectedFiles,
    setUploading,
    uploading,
    refreshing,
    thumbnailBusy,
    retrying,
    disablingImage,
    uploadError,
    setUploadError,
    previewUrls,
    refreshImages,
    activeImages,
    readyCount,
    failedCount,
    unavailableCount,
    hasProcessing,
    embeddingProgress,
    recognitionLabel,
    chooseFiles,
    upload,
    selectThumbnail,
    disableImage,
    retry,
  };
}
