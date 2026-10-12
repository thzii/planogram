import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import axios from 'axios';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertTriangle, ArrowLeft, CheckCircle2, ImagePlus, LoaderCircle, RotateCcw, Save, Star, Trash2, Upload } from 'lucide-react';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { apiErrorMessage } from '../api/errors';
import {
  createProduct,
  deleteProduct,
  disableProductImage,
  fetchBrands,
  fetchCategories,
  fetchProduct,
  fetchProductImageEmbeddings,
  fetchProductImages,
  retryProductImageEmbedding,
  setProductThumbnail,
  updateProduct,
  uploadProductImages,
} from '../api/products';
import type {
  BrandResponse,
  CategoryResponse,
  ProductImageEmbeddingResponse,
  ProductImageResponse,
  ProductRequest,
  ProductResponse,
} from '../api/products';

const inputClass = 'w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text placeholder:text-lt-dim focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10';
const MAX_IMAGE_BYTES = 1024 * 1024;
const supportedImageTypes = new Set(['image/png', 'image/jpeg', 'image/gif', 'image/bmp']);

const emptyForm = {
  skuCode: '', productName: '', brandId: '', categoryId: '', barcode: '', description: '', isActive: true,
};

type EmbeddingMap = Record<string, ProductImageEmbeddingResponse[]>;

const latestEmbedding = (items: ProductImageEmbeddingResponse[] | undefined) => items?.at(-1);

function containsUploadedFiles(
  previousImages: ProductImageResponse[],
  currentImages: ProductImageResponse[],
  files: File[],
): boolean {
  const previousIds = new Set(previousImages.map(image => image.productImageId));
  const newFileNames = currentImages
    .filter(image => !previousIds.has(image.productImageId))
    .map(image => image.originalFileName);

  return files.every(file => {
    const index = newFileNames.indexOf(file.name);
    if (index < 0) return false;
    newFileNames.splice(index, 1);
    return true;
  });
}

async function uploadImagesWithReconciliation(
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
      if (containsUploadedFiles(previousImages, currentImages, files)) return true;
    } catch {
      // Preserve the original upload error when reconciliation is unavailable.
    }
    throw uploadError;
  }
}

export default function RegisterProduct() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const editingExisting = Boolean(id);
  const [form, setForm] = useState(emptyForm);
  const [brands, setBrands] = useState<BrandResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [product, setProduct] = useState<ProductResponse | null>(null);
  const [images, setImages] = useState<ProductImageResponse[]>([]);
  const [embeddings, setEmbeddings] = useState<EmbeddingMap>({});
  const [embeddingLoadErrors, setEmbeddingLoadErrors] = useState<Set<string>>(new Set());
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [loading, setLoading] = useState(editingExisting);
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [savingDetails, setSavingDetails] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [thumbnailBusy, setThumbnailBusy] = useState<string | null>(null);
  const [retrying, setRetrying] = useState<string | null>(null);
  const [disablingImage, setDisablingImage] = useState<string | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const mounted = useRef(true);

  useEffect(() => {
    // React StrictMode intentionally runs setup -> cleanup -> setup in development.
    // Reset the flag in setup so async API responses are not discarded after its
    // verification cleanup.
    mounted.current = true;
    return () => { mounted.current = false; };
  }, []);

  const previewUrls = useMemo(() => selectedFiles.map(file => URL.createObjectURL(file)), [selectedFiles]);
  useEffect(() => () => previewUrls.forEach(url => URL.revokeObjectURL(url)), [previewUrls]);

  const refreshImages = useCallback(async (productId: string, signal?: AbortSignal) => {
    const nextImages = await fetchProductImages(productId, signal);
    if (signal?.aborted || !mounted.current) return;

    // Render persisted images immediately. A failed embedding-status request must not
    // hide images that were already uploaded successfully.
    setImages(nextImages);
    const results = await Promise.allSettled(nextImages.map(image =>
      fetchProductImageEmbeddings(productId, image.productImageId, signal)));
    if (signal?.aborted || !mounted.current) return;

    const failedImageIds = new Set(
      nextImages
        .filter((_, index) => results[index].status === 'rejected')
        .map(image => image.productImageId),
    );
    setEmbeddings(previous => {
      const nextEmbeddings: EmbeddingMap = {};
      nextImages.forEach((image, index) => {
        const result = results[index];
        if (result.status === 'fulfilled') {
          nextEmbeddings[image.productImageId] = result.value;
        } else {
          nextEmbeddings[image.productImageId] = previous[image.productImageId] ?? [];
        }
      });
      return nextEmbeddings;
    });
    setEmbeddingLoadErrors(failedImageIds);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([fetchBrands(controller.signal), fetchCategories(controller.signal)])
      .then(([brandData, categoryData]) => {
        if (controller.signal.aborted) return;
        setBrands(brandData.filter(item => item.isActive !== false));
        setCategories(categoryData.filter(item => item.isActive !== false));
      })
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load Brand and Category options.')); })
      .finally(() => { if (!controller.signal.aborted) setCatalogLoading(false); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!id) return;
    const controller = new AbortController();
    Promise.all([fetchProduct(id, controller.signal), refreshImages(id, controller.signal)])
      .then(([loadedProduct]) => {
        if (controller.signal.aborted) return;
        setProduct(loadedProduct);
        setForm(productToForm(loadedProduct));
      })
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load the Product registration.')); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [id, refreshImages]);

  const activeImages = images.filter(image => image.status === 'ACTIVE');
  const activeStatuses = activeImages.map(image => latestEmbedding(embeddings[image.productImageId])?.status);
  const readyCount = activeStatuses.filter(status => status === 'READY').length;
  const failedCount = activeStatuses.filter(status => status === 'FAILED').length;
  const unavailableCount = activeImages.filter(image => embeddingLoadErrors.has(image.productImageId)).length;
  const hasProcessing = activeImages.some(image => {
    const status = latestEmbedding(embeddings[image.productImageId])?.status;
    return status === 'PROCESSING' || (status === undefined && !embeddingLoadErrors.has(image.productImageId));
  });
  const embeddingProgress = activeImages.length === 0 ? 0 : Math.round((readyCount / activeImages.length) * 100);

  useEffect(() => {
    if (!product || !hasProcessing) return;
    const controller = new AbortController();
    const timer = window.setTimeout(() => {
      setRefreshing(true);
      refreshImages(product.productId, controller.signal)
        .catch(err => { if (!controller.signal.aborted) setUploadError(apiErrorMessage(err, 'Failed to refresh embedding status.')); })
        .finally(() => { if (!controller.signal.aborted) setRefreshing(false); });
    }, 2500);
    return () => { window.clearTimeout(timer); controller.abort(); };
  }, [product, hasProcessing, embeddings, refreshImages]);

  const recognitionLabel = useMemo(() => {
    if (product?.isActive === false) return 'Product inactive — recognition disabled';
    if (activeImages.length === 0) return 'Reference images required';
    if (readyCount === activeImages.length) return 'Ready for recognition';
    if (hasProcessing) return `Generating embeddings (${readyCount}/${activeImages.length})`;
    if (unavailableCount > 0) return `Embedding status unavailable (${unavailableCount})`;
    if (readyCount > 0) return `Partially ready (${readyCount}/${activeImages.length})`;
    return 'Embedding failed';
  }, [activeImages.length, hasProcessing, product?.isActive, readyCount, unavailableCount]);

  const submitProduct = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submitting || product) return;
    setError(null);
    setSuccess(null);
    const skuCode = form.skuCode.trim();
    const productName = form.productName.trim();
    if (!skuCode) return setError('SKU Code is required.');
    if (!productName) return setError('Product Name is required.');
    if (selectedFiles.length === 0) return setUploadError('Select at least one reference image to register this SKU.');
    setUploadError(null);
    const request: ProductRequest = {
      skuCode, productName,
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
      window.history.replaceState(null, '', `/products/${encodeURIComponent(created.productId)}/setup`);

      setUploading(true);
      let responseRecovered = false;
      try {
        responseRecovered = await uploadImagesWithReconciliation(created.productId, selectedFiles, []);
      } catch (err) {
        if (mounted.current) {
          setUploadError(apiErrorMessage(err, 'The Product was created, but image upload failed. Your selected images were kept so you can retry.'));
          setSuccess(`Product ${created.skuCode || created.productId} was created.`);
        }
        return;
      }

      if (!mounted.current) return;
      setSelectedFiles([]);
      try {
        await refreshImages(created.productId);
        if (mounted.current) {
          setSuccess(responseRecovered
            ? `Product ${created.skuCode || created.productId} and its images were saved. The upload response was interrupted, so RetailVision verified them from the server.`
            : `Product ${created.skuCode || created.productId} and its reference images were registered. Embeddings are being generated.`);
        }
      } catch (err) {
        if (mounted.current) {
          setUploadError(apiErrorMessage(err, 'Images were uploaded, but embedding status could not be loaded. Reload this page to check progress.'));
          setSuccess(`Product ${created.skuCode || created.productId} and its reference images were registered.`);
        }
      }
    } catch (err) {
      if (mounted.current) setError(productSaveErrorMessage(err, 'create'));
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
    if (!skuCode) return setError('SKU Code is required.');
    if (!productName) return setError('Product Name is required.');
    if (product.isActive !== false && !form.isActive
      && !window.confirm('Deactivate this Product? Existing Planograms and Inspection history will be preserved, but it cannot be added to new Planogram blocks or used for recognition.')) return;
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
      setSuccess(`Product ${updated.skuCode || updated.productId} was updated.`);
    } catch (err) {
      if (mounted.current) setError(productSaveErrorMessage(err));
    } finally {
      if (mounted.current) setSavingDetails(false);
    }
  };

  const chooseFiles = (event: ChangeEvent<HTMLInputElement>) => {
    setUploadError(null);
    const files = Array.from(event.target.files ?? []);
    event.target.value = '';
    if (files.length === 0) return;
    const unsupported = files.find(file => !supportedImageTypes.has(file.type));
    if (unsupported) return setUploadError(`${unsupported.name} is not a supported PNG, JPEG, GIF, or BMP image.`);
    const oversized = files.find(file => file.size <= 0 || file.size > MAX_IMAGE_BYTES);
    if (oversized) return setUploadError(`${oversized.name} must be larger than 0 bytes and no more than 1 MB.`);
    setSelectedFiles(files);
  };

  const upload = async () => {
    if (!product || product.isActive === false || selectedFiles.length === 0 || uploading) return;
    setUploading(true);
    setUploadError(null);
    setSuccess(null);
    try {
      const responseRecovered = await uploadImagesWithReconciliation(product.productId, selectedFiles, images);
      if (!mounted.current) return;
      setSelectedFiles([]);
      try {
        await refreshImages(product.productId);
        if (mounted.current) {
          setSuccess(responseRecovered
            ? 'Images were saved. The upload response was interrupted, so RetailVision verified them from the server.'
            : 'Reference images uploaded. Embeddings are being generated by the AI worker.');
        }
      } catch (err) {
        if (mounted.current) {
          setUploadError(apiErrorMessage(err, 'Images were uploaded, but embedding status could not be loaded. Reload this page to check progress.'));
          setSuccess('Reference images uploaded successfully.');
        }
      }
    } catch (err) {
      if (mounted.current) {
        setUploadError(apiErrorMessage(err, 'Image upload failed and no matching images were found on the server. Your selected files were kept so you can retry.'));
      }
    } finally {
      if (mounted.current) setUploading(false);
    }
  };

  const selectThumbnail = async (image: ProductImageResponse) => {
    if (!product || product.isActive === false || image.thumbnail || thumbnailBusy) return;
    setThumbnailBusy(image.productImageId);
    setUploadError(null);
    try {
      await setProductThumbnail(product.productId, image.productImageId);
      const [, refreshedProduct] = await Promise.all([
        refreshImages(product.productId),
        fetchProduct(product.productId),
      ]);
      if (mounted.current) setProduct(refreshedProduct);
      if (mounted.current) setSuccess('Thumbnail updated.');
    } catch (err) {
      if (mounted.current) setUploadError(apiErrorMessage(err, 'Failed to update thumbnail.'));
    } finally {
      if (mounted.current) setThumbnailBusy(null);
    }
  };

  const disableImage = async (image: ProductImageResponse) => {
    if (!product || image.status !== 'ACTIVE' || disablingImage) return;
    if (!window.confirm(`Disable ${image.originalFileName || 'this reference image'}? Its MinIO object will be retained, but its embeddings will no longer be recognition candidates.`)) return;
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
      setSuccess('Reference image disabled. The source object was retained and inactive embeddings are excluded from recognition.');
    } catch (err) {
      if (mounted.current) setUploadError(apiErrorMessage(err, 'Failed to disable reference image.'));
    } finally {
      if (mounted.current) setDisablingImage(null);
    }
  };

  const retry = async (image: ProductImageResponse, embedding: ProductImageEmbeddingResponse) => {
    if (!product || retrying) return;
    setRetrying(embedding.embeddingId);
    setUploadError(null);
    try {
      await retryProductImageEmbedding(product.productId, image.productImageId, embedding.embeddingId);
      await refreshImages(product.productId);
      if (mounted.current) setSuccess(`Embedding retry queued for ${image.originalFileName || 'reference image'}.`);
    } catch (err) {
      if (mounted.current) setUploadError(apiErrorMessage(err, 'Failed to retry embedding.'));
    } finally {
      if (mounted.current) setRetrying(null);
    }
  };

  const deletePermanently = async () => {
    if (!product || deleting) return;
    const confirmation = window.prompt(
      `Permanently delete ${product.productName || 'this Product'} and all of its reference images and embeddings?\n\n` +
      `This cannot be undone. Type the SKU code "${product.skuCode}" to confirm.`,
    );
    if (confirmation === null) return;
    if (confirmation.trim() !== product.skuCode) {
      setError('SKU confirmation did not match. The Product was not deleted.');
      return;
    }
    setDeleting(true);
    setError(null);
    setSuccess(null);
    try {
      await deleteProduct(product.productId);
      navigate('/products', {
        replace: true,
        state: { notice: `Product ${product.skuCode || product.productId} was permanently deleted.` },
      });
    } catch (err) {
      if (mounted.current) setError(apiErrorMessage(err,
        'Failed to delete Product. Deactivate it if it must remain referenced by existing Planograms.'));
    } finally {
      if (mounted.current) setDeleting(false);
    }
  };

  if (loading) return <div className="min-h-screen bg-lt-bg"><Navbar /><p role="status" className="pt-32 text-center text-lt-muted">Loading Product registration...</p></div>;

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5 max-w-6xl mx-auto">
        <Link to="/products" className="inline-flex items-center gap-2 text-[#e8702a] text-sm"><ArrowLeft className="w-4 h-4" /> Back to Product Catalog</Link>
        <div className="mt-6 mb-9">
          <SectionLabel className="mb-4">Product Catalog</SectionLabel>
          <h1 className="font-space text-3xl sm:text-4xl font-semibold text-lt-text">{product ? 'Manage Product' : 'Register a new SKU'}</h1>
          <p className="mt-3 text-lt-muted max-w-2xl">{product ? 'Edit canonical Product details, active status, reference images, thumbnails, and embedding lifecycle.' : 'Enter Product details and reference images once. RetailVision will create the SKU, upload its images, and track embedding generation.'}</p>
        </div>

        {error && <div role="alert" className="mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">{error}</div>}
        {success && <div role="status" className="mb-6 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700">{success}</div>}

        {!product ? (
          <form onSubmit={submitProduct} className="lt-card p-6 sm:p-8">
            <fieldset disabled={submitting || catalogLoading} className="disabled:opacity-70">
              <div className="flex items-center gap-3 mb-6"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">1</span><h2 className="text-xl font-medium text-lt-text">Product information</h2></div>
              <div className="grid sm:grid-cols-2 gap-5 text-sm text-lt-muted">
                <label className="space-y-2">SKU Code <span className="text-red-500">*</span>
                  <input autoFocus required maxLength={150} className={inputClass} value={form.skuCode} onChange={event => setForm({ ...form, skuCode: event.target.value })} placeholder="e.g. SKU-COFFEE-250" />
                </label>
                <label className="space-y-2">Product Name <span className="text-red-500">*</span>
                  <input required maxLength={255} className={inputClass} value={form.productName} onChange={event => setForm({ ...form, productName: event.target.value })} placeholder="Product display name" />
                </label>
                <label className="space-y-2">Brand
                  <select className={inputClass} value={form.brandId} onChange={event => setForm({ ...form, brandId: event.target.value })}><option value="">No brand</option>{brands.map(brand => <option key={brand.brandId} value={brand.brandId}>{brand.brandName}</option>)}</select>
                </label>
                <label className="space-y-2">Category
                  <select className={inputClass} value={form.categoryId} onChange={event => setForm({ ...form, categoryId: event.target.value })}><option value="">No category</option>{categories.map(category => <option key={category.categoryId} value={category.categoryId}>{category.categoryName}</option>)}</select>
                </label>
                <label className="space-y-2 sm:col-span-2">Barcode
                  <input maxLength={100} className={inputClass} value={form.barcode} onChange={event => setForm({ ...form, barcode: event.target.value })} placeholder="Optional barcode" />
                </label>
                <label className="space-y-2 sm:col-span-2">Description
                  <textarea rows={4} className={inputClass} value={form.description} onChange={event => setForm({ ...form, description: event.target.value })} placeholder="Optional Product description" />
                </label>
              </div>

              <div className="mt-8 border-t border-lt-border pt-7">
                <div className="flex items-center gap-3 mb-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">2</span><h2 className="text-xl font-medium text-lt-text">Reference images <span className="text-red-500">*</span></h2></div>
                <p className="text-sm text-lt-muted mb-5">Choose one or more clear Product images. PNG, JPEG, GIF, or BMP; maximum 1 MB per image.</p>
                <label className="block border-2 border-dashed border-lt-border rounded-2xl p-7 text-center cursor-pointer transition-colors hover:border-[#e8702a]/50">
                  <ImagePlus className="w-8 h-8 text-[#e8702a] mx-auto mb-3" /><span className="text-lt-text font-medium">Choose reference images</span><span className="block text-sm text-lt-muted mt-1">You can select multiple files</span>
                  <input className="sr-only" type="file" multiple accept="image/png,image/jpeg,image/gif,image/bmp" onChange={chooseFiles} />
                </label>
                {selectedFiles.length > 0 && <div className="mt-5"><div className="grid grid-cols-2 sm:grid-cols-4 gap-3">{selectedFiles.map((file, index) => <div key={`${file.name}-${file.lastModified}`} className="rounded-xl border border-lt-border bg-lt-elevated p-2"><img src={previewUrls[index]} alt={`Preview ${file.name}`} className="w-full h-28 object-contain rounded-lg" /><p className="mt-2 text-xs text-lt-muted truncate">{file.name}</p></div>)}</div><button type="button" onClick={() => setSelectedFiles([])} className="mt-4 px-4 py-2.5 rounded-full border border-lt-border text-lt-muted">Clear images</button></div>}
                {uploadError && <p role="alert" className="mt-4 text-sm text-red-600">{uploadError}</p>}
              </div>

              <button type="submit" disabled={submitting || catalogLoading || selectedFiles.length === 0} className="mt-7 inline-flex items-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium disabled:opacity-40">{submitting ? <><LoaderCircle className="w-4 h-4 animate-spin" />{uploading ? 'Uploading reference images...' : 'Creating Product...'}</> : <><Upload className="w-4 h-4" />Register Product</>}</button>
              {selectedFiles.length === 0 && <p className="mt-3 text-xs text-lt-muted">At least one reference image is required to register a recognition-ready SKU.</p>}
            </fieldset>
          </form>
        ) : (
          <div className="space-y-6">
            <section className="lt-card p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div><p className="text-xs uppercase tracking-[0.18em] text-lt-dim">{product.skuCode}</p><h2 className="text-2xl font-medium text-lt-text mt-1">{product.productName}</h2><p className="text-sm text-lt-muted mt-1">{product.brandName || 'No brand'} · {product.categoryName || 'No category'}</p></div>
              <div className={`inline-flex items-center gap-2 rounded-full px-4 py-2 text-sm font-medium ${product.isActive === false ? 'bg-lt-elevated text-lt-muted' : readyCount === activeImages.length && readyCount > 0 ? 'bg-green-100 text-green-700' : hasProcessing ? 'bg-amber-100 text-amber-700' : 'bg-lt-elevated text-lt-muted'}`}>
                {product.isActive !== false && readyCount === activeImages.length && readyCount > 0 ? <CheckCircle2 className="w-4 h-4" /> : product.isActive !== false && hasProcessing ? <LoaderCircle className="w-4 h-4 animate-spin" /> : <AlertTriangle className="w-4 h-4" />}{recognitionLabel}
              </div>
            </section>

            <section className="lt-card p-6 sm:p-8" aria-label="Registration progress">
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3 mb-5"><div><SectionLabel className="mb-2">Registration Progress</SectionLabel><h2 className="text-xl font-medium text-lt-text">Recognition setup</h2></div><p className="text-sm font-medium text-lt-muted">{recognitionLabel}</p></div>
              <div className="grid sm:grid-cols-3 gap-3">
                <ProgressStep label="Product created" detail={product.productId} state="complete" />
                <ProgressStep label="Images uploaded" detail={uploading ? 'Uploading...' : activeImages.length > 0 ? `${activeImages.length} active image${activeImages.length === 1 ? '' : 's'}` : 'Waiting for images'} state={uploading ? 'active' : activeImages.length > 0 ? 'complete' : 'pending'} />
                <ProgressStep label="Embeddings generated" detail={activeImages.length > 0 ? `${readyCount}/${activeImages.length} READY${failedCount > 0 ? ` · ${failedCount} FAILED` : ''}${unavailableCount > 0 ? ` · ${unavailableCount} UNAVAILABLE` : ''}` : 'Starts after upload'} state={readyCount > 0 && readyCount === activeImages.length ? 'complete' : hasProcessing ? 'active' : failedCount > 0 ? 'failed' : 'pending'} />
              </div>
              {activeImages.length > 0 && <div className="mt-5"><div className="mb-2 flex items-center justify-between text-xs text-lt-muted"><span>Embedding progress</span><span>{embeddingProgress}%</span></div><div className="h-2.5 overflow-hidden rounded-full bg-lt-elevated"><div className={`h-full rounded-full transition-all duration-500 ${failedCount > 0 && !hasProcessing ? 'bg-red-500' : 'bg-[#e8702a]'}`} style={{ width: `${embeddingProgress}%` }} /></div></div>}
            </section>

            <form onSubmit={saveProductDetails} className="lt-card p-6 sm:p-8">
              <div className="flex items-center justify-between gap-4 mb-6"><div><SectionLabel className="mb-2">Product Details</SectionLabel><h2 className="text-xl font-medium text-lt-text">Canonical product information</h2></div><span className={`rounded-full px-3 py-1 text-[10px] font-semibold tracking-wider ${form.isActive ? 'bg-green-100 text-green-700' : 'bg-lt-elevated text-lt-muted'}`}>{form.isActive ? 'ACTIVE' : 'INACTIVE'}</span></div>
              <fieldset disabled={savingDetails || catalogLoading} className="disabled:opacity-70">
                <div className="grid sm:grid-cols-2 gap-5 text-sm text-lt-muted">
                  <label className="space-y-2">SKU Code <span className="text-red-500">*</span><input required maxLength={150} className={inputClass} value={form.skuCode} onChange={event => setForm({ ...form, skuCode: event.target.value })} /></label>
                  <label className="space-y-2">Product Name <span className="text-red-500">*</span><input required maxLength={255} className={inputClass} value={form.productName} onChange={event => setForm({ ...form, productName: event.target.value })} /></label>
                  <label className="space-y-2">Brand<select className={inputClass} value={form.brandId} onChange={event => setForm({ ...form, brandId: event.target.value })}><option value="">No brand</option>{brands.map(brand => <option key={brand.brandId} value={brand.brandId}>{brand.brandName}</option>)}</select></label>
                  <label className="space-y-2">Category<select className={inputClass} value={form.categoryId} onChange={event => setForm({ ...form, categoryId: event.target.value })}><option value="">No category</option>{categories.map(category => <option key={category.categoryId} value={category.categoryId}>{category.categoryName}</option>)}</select></label>
                  <label className="space-y-2 sm:col-span-2">Barcode<input maxLength={100} className={inputClass} value={form.barcode} onChange={event => setForm({ ...form, barcode: event.target.value })} placeholder="Optional barcode" /></label>
                  <label className="space-y-2 sm:col-span-2">Description<textarea rows={4} className={inputClass} value={form.description} onChange={event => setForm({ ...form, description: event.target.value })} placeholder="Optional Product description" /></label>
                  <label className="sm:col-span-2 flex items-center justify-between rounded-xl border border-lt-border px-4 py-3"><span><span className="block font-medium text-lt-text">Active Product</span><span className="text-xs text-lt-muted">Inactive Products stay in existing Planograms and history, but are excluded from new blocks and recognition.</span></span><input type="checkbox" checked={form.isActive} onChange={event => setForm({ ...form, isActive: event.target.checked })} className="h-4 w-4 accent-[#e8702a]" /></label>
                </div>
                <button type="submit" disabled={savingDetails || catalogLoading} className="mt-7 inline-flex items-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"><Save className="w-4 h-4" />{savingDetails ? 'Saving Product...' : 'Save Product'}</button>
              </fieldset>
            </form>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">2</span><h2 className="text-xl font-medium text-lt-text">Reference images</h2></div>
              <p className="text-sm text-lt-muted mb-6">Choose multiple clear product images. PNG, JPEG, GIF, or BMP; maximum 1 MB per image. The Product remains available if an upload fails.</p>
              {product.isActive === false && <p className="mb-5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">Reactivate this Product before uploading images or changing recognition settings.</p>}
              <label className={`block border-2 border-dashed border-lt-border rounded-2xl p-7 text-center transition-colors ${product.isActive === false ? 'cursor-not-allowed opacity-50' : 'cursor-pointer hover:border-[#e8702a]/50'}`}>
                <ImagePlus className="w-8 h-8 text-[#e8702a] mx-auto mb-3" /><span className="text-lt-text font-medium">Choose reference images</span><span className="block text-sm text-lt-muted mt-1">You can select multiple files</span>
                <input disabled={product.isActive === false} className="sr-only" type="file" multiple accept="image/png,image/jpeg,image/gif,image/bmp" onChange={chooseFiles} />
              </label>
              {selectedFiles.length > 0 && <div className="mt-5"><div className="grid grid-cols-2 sm:grid-cols-4 gap-3">{selectedFiles.map((file, index) => <div key={`${file.name}-${file.lastModified}`} className="rounded-xl border border-lt-border bg-lt-elevated p-2"><img src={previewUrls[index]} alt={`Preview ${file.name}`} className="w-full h-28 object-contain rounded-lg" /><p className="mt-2 text-xs text-lt-muted truncate">{file.name}</p></div>)}</div><div className="flex gap-3 mt-4"><button type="button" disabled={uploading || product.isActive === false} onClick={upload} className="inline-flex items-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white px-5 py-2.5 rounded-full font-medium disabled:opacity-40"><Upload className="w-4 h-4" />{uploading ? 'Uploading...' : `Upload ${selectedFiles.length} image${selectedFiles.length === 1 ? '' : 's'}`}</button><button type="button" disabled={uploading} onClick={() => setSelectedFiles([])} className="px-4 py-2.5 rounded-full border border-lt-border text-lt-muted">Clear</button></div></div>}
              {uploadError && <p role="alert" className="mt-4 text-sm text-red-600">{uploadError}</p>}
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center justify-between gap-4 mb-5"><div className="flex items-center gap-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">3</span><h2 className="text-xl font-medium text-lt-text">Embedding lifecycle</h2></div>{refreshing && <span role="status" className="text-xs text-lt-muted">Refreshing...</span>}</div>
              {images.length === 0 ? <p className="text-sm text-lt-muted">No reference images yet. Upload images above to start embedding generation.</p> : <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">{images.map(image => {
                const embedding = latestEmbedding(embeddings[image.productImageId]);
                const status = embeddingLoadErrors.has(image.productImageId) ? 'UNAVAILABLE' : embedding?.status || 'PROCESSING';
                return <article key={image.productImageId} className={`rounded-2xl border border-lt-border bg-lt-elevated overflow-hidden ${image.status !== 'ACTIVE' ? 'opacity-65' : ''}`}>
                  <div className="relative bg-white/60"><MediaImage src={image.imageUrl} alt={image.originalFileName || 'Product reference'} className="w-full h-44 object-contain" />{image.thumbnail && <span className="absolute top-2 right-2 inline-flex items-center gap-1 bg-[#0F1115] text-white text-[10px] px-2 py-1 rounded-full"><Star className="w-3 h-3" /> Thumbnail</span>}</div>
                  <div className="p-4">
                    <div className="flex items-center justify-between gap-2"><p className="text-sm text-lt-text truncate">{image.originalFileName || image.productImageId}</p><span className="text-[9px] font-semibold tracking-wider text-lt-dim">{image.status}</span></div>
                    <div className={`mt-3 inline-flex items-center gap-1.5 text-xs font-semibold ${status === 'READY' ? 'text-green-700' : status === 'FAILED' ? 'text-red-600' : status === 'INACTIVE' || status === 'UNAVAILABLE' ? 'text-lt-dim' : 'text-amber-700'}`}>{status === 'READY' ? <CheckCircle2 className="w-4 h-4" /> : status === 'FAILED' || status === 'UNAVAILABLE' ? <AlertTriangle className="w-4 h-4" /> : <LoaderCircle className={`w-4 h-4 ${status === 'PROCESSING' ? 'animate-spin' : ''}`} />}{status}</div>
                    <div className="flex flex-wrap gap-2 mt-4">
                      <button type="button" disabled={product.isActive === false || image.thumbnail || image.status !== 'ACTIVE' || thumbnailBusy !== null} onClick={() => selectThumbnail(image)} className="text-xs px-3 py-2 rounded-full border border-lt-border text-lt-text disabled:opacity-40">{thumbnailBusy === image.productImageId ? 'Saving...' : image.thumbnail ? 'Current thumbnail' : 'Set thumbnail'}</button>
                      {status === 'FAILED' && embedding && image.status === 'ACTIVE' && <button type="button" disabled={product.isActive === false || retrying !== null} onClick={() => retry(image, embedding)} className="inline-flex items-center gap-1 text-xs px-3 py-2 rounded-full bg-red-50 text-red-700 disabled:opacity-40"><RotateCcw className="w-3 h-3" />{retrying === embedding.embeddingId ? 'Retrying...' : 'Retry embedding'}</button>}
                      {image.status === 'ACTIVE' && <button type="button" disabled={disablingImage !== null} onClick={() => disableImage(image)} className="inline-flex items-center gap-1 text-xs px-3 py-2 rounded-full border border-red-200 text-red-700 disabled:opacity-40"><Trash2 className="w-3 h-3" />{disablingImage === image.productImageId ? 'Disabling...' : 'Disable image'}</button>}
                    </div>
                  </div>
                </article>;
              })}</div>}
            </section>

            <section className="rounded-2xl border border-red-200 bg-red-50 p-6 sm:p-8">
              <SectionLabel className="mb-2">Danger Zone</SectionLabel>
              <h2 className="text-xl font-medium text-red-800">Permanently delete Product</h2>
              <p className="mt-2 max-w-3xl text-sm text-red-700">This removes the Product, its SQL image records, embeddings, and managed MinIO objects. Historical Inspection snapshots remain immutable. Products used by a Planogram or still generating embeddings cannot be deleted.</p>
              <button type="button" disabled={deleting} onClick={deletePermanently} className="mt-5 inline-flex items-center gap-2 rounded-full bg-red-700 px-5 py-2.5 text-sm font-medium text-white hover:bg-red-800 disabled:opacity-40">
                <Trash2 className="h-4 w-4" />{deleting ? 'Deleting Product...' : 'Delete Product permanently'}
              </button>
            </section>

            <div className="flex flex-wrap items-center gap-4"><Link to="/products" className="bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium">View Product in Catalog</Link>{readyCount === 0 && <span className="text-sm text-lt-muted">Catalog will show Recognition Ready only after a real embedding reaches READY.</span>}</div>
          </div>
        )}
      </main>
    </div>
  );
}

function productToForm(product: ProductResponse) {
  return {
    skuCode: product.skuCode ?? '',
    productName: product.productName ?? '',
    brandId: product.brandId ?? '',
    categoryId: product.categoryId ?? '',
    barcode: product.barcode ?? '',
    description: product.description ?? '',
    isActive: product.isActive !== false,
  };
}

function ProgressStep({ label, detail, state }: { label: string; detail: string; state: 'complete' | 'active' | 'pending' | 'failed' }) {
  const styles = state === 'complete'
    ? 'border-green-200 bg-green-50 text-green-700'
    : state === 'active'
      ? 'border-amber-200 bg-amber-50 text-amber-700'
      : state === 'failed'
        ? 'border-red-200 bg-red-50 text-red-700'
        : 'border-lt-border bg-lt-elevated text-lt-muted';
  return <div className={`rounded-xl border p-4 ${styles}`}><div className="flex items-center gap-2 text-sm font-semibold">{state === 'complete' ? <CheckCircle2 className="w-4 h-4" /> : state === 'active' ? <LoaderCircle className="w-4 h-4 animate-spin" /> : state === 'failed' ? <AlertTriangle className="w-4 h-4" /> : <span className="w-4 h-4 rounded-full border border-current" />}{label}</div><p className="mt-2 text-xs opacity-80 truncate" title={detail}>{detail}</p></div>;
}

function productSaveErrorMessage(error: unknown, operation: 'create' | 'update' = 'update'): string {
  if (axios.isAxiosError(error) && error.response?.status === 409) {
    return 'SKU Code already exists in your organization.';
  }
  if (axios.isAxiosError(error) && error.response?.status === 400) {
    return 'Some Product fields are invalid. Check required fields and maximum lengths.';
  }
  return apiErrorMessage(error, `Failed to ${operation} Product.`);
}
