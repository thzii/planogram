import { useEffect, useRef, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { apiErrorMessage } from "../../../api/errors";
import {
  createProduct,
  deleteProduct,
  fetchBrands,
  fetchCategories,
  fetchProduct,
  updateProduct,
  type BrandResponse,
  type CategoryResponse,
  type ProductRequest,
  type ProductResponse,
} from "../../../api/products";
import { useFeedback } from "../../../components/feedback/feedbackContext";
import { t } from "../../../i18n/core";
import {
  emptyForm,
  productSaveErrorMessage,
  productToForm,
  uploadImagesWithReconciliation,
} from "../productForm";
import useProductImages from "./useProductImages";

export default function useProductEditor(
  id: string | undefined,
  returnTo: string,
) {
  const navigate = useNavigate();
  const { confirm, prompt } = useFeedback();
  const editingExisting = Boolean(id);
  const [form, setForm] = useState(emptyForm);
  const [brands, setBrands] = useState<BrandResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [product, setProduct] = useState<ProductResponse | null>(null);
  const [loading, setLoading] = useState(editingExisting);
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [savingDetails, setSavingDetails] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const mounted = useRef(true);

  useEffect(() => {
    // React StrictMode intentionally runs setup -> cleanup -> setup in development.
    // Reset the flag in setup so async API responses are not discarded after its
    // verification cleanup.
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);

  const {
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
  } = useProductImages({ product, setProduct, setForm, mounted, setSuccess });

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBrands(controller.signal),
      fetchCategories(controller.signal),
    ])
      .then(([brandData, categoryData]) => {
        if (controller.signal.aborted) return;
        setBrands(brandData.filter((item) => item.isActive !== false));
        setCategories(categoryData.filter((item) => item.isActive !== false));
      })
      .catch((err) => {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(
              err,
              t("Failed to load Brand and Category options."),
            ),
          );
      })
      .finally(() => {
        if (!controller.signal.aborted) setCatalogLoading(false);
      });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!id) return;
    const controller = new AbortController();
    Promise.all([
      fetchProduct(id, controller.signal),
      refreshImages(id, controller.signal),
    ])
      .then(([loadedProduct]) => {
        if (controller.signal.aborted) return;
        setProduct(loadedProduct);
        setForm(productToForm(loadedProduct));
      })
      .catch((err) => {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(err, t("Failed to load the Product registration.")),
          );
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [id, refreshImages]);

  const submitProduct = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submitting || product) return;
    setError(null);
    setSuccess(null);
    const skuCode = form.skuCode.trim();
    const productName = form.productName.trim();
    if (!skuCode) return setError(t("SKU Code is required."));
    if (!productName) return setError(t("Product Name is required."));
    if (selectedFiles.length === 0)
      return setUploadError(
        t("Select at least one reference image to register this SKU."),
      );
    setUploadError(null);
    const request: ProductRequest = {
      skuCode,
      productName,
      brandId: form.brandId || null,
      categoryId: form.categoryId || null,
      barcode: form.barcode.trim() || null,
      description: form.description.trim() || null,
      isActive: true,
    };
    const controller = new AbortController();
    setSubmitting(true);
    try {
      const created = await createProduct(request, controller.signal);
      if (!mounted.current) return;
      setProduct(created);
      setForm(productToForm(created));
      window.history.replaceState(
        null,
        "",
        `/products/${encodeURIComponent(created.productId)}/setup`,
      );

      setUploading(true);
      let responseRecovered = false;
      try {
        responseRecovered = await uploadImagesWithReconciliation(
          created.productId,
          selectedFiles,
          [],
        );
      } catch (err) {
        if (mounted.current) {
          setUploadError(
            apiErrorMessage(
              err,
              t(
                "The Product was created, but image upload failed. Your selected images were kept so you can retry.",
              ),
            ),
          );
          setSuccess(
            t("Product {value0} was created.", {
              value0: created.skuCode || created.productId,
            }),
          );
        }
        return;
      }

      if (!mounted.current) return;
      setSelectedFiles([]);
      try {
        await refreshImages(created.productId);
        if (mounted.current) {
          setSuccess(
            responseRecovered
              ? t(
                  "Product {value0} and its images were saved. The upload response was interrupted, so RetailVision verified them from the server.",
                  { value0: created.skuCode || created.productId },
                )
              : t(
                  "Product {value0} and its reference images were registered. Embeddings are being generated.",
                  { value0: created.skuCode || created.productId },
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
          setSuccess(
            t("Product {value0} and its reference images were registered.", {
              value0: created.skuCode || created.productId,
            }),
          );
        }
      }
    } catch (err) {
      if (mounted.current) setError(productSaveErrorMessage(err, "create"));
    } finally {
      if (mounted.current) setUploading(false);
      if (mounted.current) setSubmitting(false);
    }
  };

  const saveProductDetails = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!product || savingDetails) return;
    setError(null);
    setSuccess(null);
    const skuCode = form.skuCode.trim();
    const productName = form.productName.trim();
    if (!skuCode) return setError(t("SKU Code is required."));
    if (!productName) return setError(t("Product Name is required."));
    if (
      product.isActive !== false &&
      !form.isActive &&
      !(await confirm({
        title: t("Deactivate product?"),
        description: t(
          "Existing planograms and inspection history will be preserved. This product will be unavailable for new planogram blocks and recognition.",
        ),
        confirmLabel: t("Deactivate product"),
        danger: true,
      }))
    )
      return;
    const request: ProductRequest = {
      skuCode,
      productName,
      brandId: form.brandId || null,
      categoryId: form.categoryId || null,
      barcode: form.barcode.trim() || null,
      description: form.description.trim() || null,
      isActive: form.isActive,
    };
    setSavingDetails(true);
    try {
      const updated = await updateProduct(product.productId, request);
      if (!mounted.current) return;
      setProduct(updated);
      setForm(productToForm(updated));
      setSuccess(
        t("Product {value0} was updated.", {
          value0: updated.skuCode || updated.productId,
        }),
      );
    } catch (err) {
      if (mounted.current) setError(productSaveErrorMessage(err));
    } finally {
      if (mounted.current) setSavingDetails(false);
    }
  };

  const deletePermanently = async () => {
    if (!product || deleting) return;
    const confirmationCode = product.skuCode || product.productId;
    const confirmation = await prompt({
      title: t("Permanently delete product?"),
      description: t(
        "This will permanently delete {value0}, its reference images and embeddings. This cannot be undone.",
        { value0: product.productName || "this product" },
      ),
      confirmLabel: t("Delete permanently"),
      danger: true,
      inputLabel: product.skuCode
        ? t("Type the SKU code to confirm")
        : t("Type the product ID to confirm"),
      inputRequired: true,
      match: confirmationCode,
    });
    if (confirmation === null) return;
    if (confirmation.trim() !== confirmationCode) {
      setError(
        t("SKU confirmation did not match. The Product was not deleted."),
      );
      return;
    }
    setDeleting(true);
    setError(null);
    setSuccess(null);
    try {
      await deleteProduct(product.productId);
      navigate(returnTo, {
        replace: true,
        state: {
          notice: t("Product {value0} was permanently deleted.", {
            value0: product.skuCode || product.productId,
          }),
        },
      });
    } catch (err) {
      if (mounted.current)
        setError(
          apiErrorMessage(
            err,
            t(
              "Failed to delete Product. Deactivate it if it must remain referenced by existing Planograms.",
            ),
          ),
        );
    } finally {
      if (mounted.current) setDeleting(false);
    }
  };

  return {
    form,
    setForm,
    brands,
    categories,
    product,
    loading,
    catalogLoading,
    submitting,
    savingDetails,
    deleting,
    error,
    success,
    submitProduct,
    saveProductDetails,
    deletePermanently,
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
    previewUrls,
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
