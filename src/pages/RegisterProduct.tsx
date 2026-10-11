import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AlertTriangle, ArrowLeft, CheckCircle2, ImagePlus, LoaderCircle, RotateCcw, Star, Upload } from 'lucide-react';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { apiErrorMessage } from '../api/errors';
import {
  createProduct,
  fetchBrands,
  fetchCategories,
  fetchProduct,
  fetchProductImageEmbeddings,
  fetchProductImages,
  retryProductImageEmbedding,
  setProductThumbnail,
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
  skuCode: '', productName: '', brandId: '', categoryId: '', barcode: '', description: '',
};

type EmbeddingMap = Record<string, ProductImageEmbeddingResponse[]>;

const latestEmbedding = (items: ProductImageEmbeddingResponse[] | undefined) => items?.at(-1);

export default function RegisterProduct() {
  const { id } = useParams<{ id: string }>();
  const editingExisting = Boolean(id);
  const [form, setForm] = useState(emptyForm);
  const [brands, setBrands] = useState<BrandResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [product, setProduct] = useState<ProductResponse | null>(null);
  const [images, setImages] = useState<ProductImageResponse[]>([]);
  const [embeddings, setEmbeddings] = useState<EmbeddingMap>({});
  const [selectedFiles, setSelectedFiles] = useState<File[]>([]);
  const [loading, setLoading] = useState(editingExisting);
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [thumbnailBusy, setThumbnailBusy] = useState<string | null>(null);
  const [retrying, setRetrying] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const mounted = useRef(true);

  useEffect(() => () => { mounted.current = false; }, []);

  const previewUrls = useMemo(() => selectedFiles.map(file => URL.createObjectURL(file)), [selectedFiles]);
  useEffect(() => () => previewUrls.forEach(url => URL.revokeObjectURL(url)), [previewUrls]);

  const refreshImages = useCallback(async (productId: string, signal?: AbortSignal) => {
    const nextImages = await fetchProductImages(productId, signal);
    const pairs = await Promise.all(nextImages.map(async image => [
      image.productImageId,
      await fetchProductImageEmbeddings(productId, image.productImageId, signal),
    ] as const));
    if (signal?.aborted || !mounted.current) return;
    setImages(nextImages);
    setEmbeddings(Object.fromEntries(pairs));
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
      .then(([loadedProduct]) => { if (!controller.signal.aborted) setProduct(loadedProduct); })
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load the Product registration.')); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [id, refreshImages]);

  const activeImages = images.filter(image => image.status === 'ACTIVE');
  const activeStatuses = activeImages.map(image => latestEmbedding(embeddings[image.productImageId])?.status);
  const readyCount = activeStatuses.filter(status => status === 'READY').length;
  const hasProcessing = activeStatuses.some(status => status === 'PROCESSING' || status === undefined);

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
    if (activeImages.length === 0) return 'Reference images required';
    if (readyCount === activeImages.length) return 'Ready for recognition';
    if (hasProcessing) return `Generating embeddings (${readyCount}/${activeImages.length})`;
    if (readyCount > 0) return `Partially ready (${readyCount}/${activeImages.length})`;
    return 'Embedding failed';
  }, [activeImages.length, hasProcessing, readyCount]);

  const submitProduct = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submitting || product) return;
    setError(null);
    setSuccess(null);
    const skuCode = form.skuCode.trim();
    const productName = form.productName.trim();
    if (!skuCode) return setError('SKU Code is required.');
    if (!productName) return setError('Product Name is required.');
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
      setSuccess(`Product ${created.skuCode || created.productId} was created. Add reference images to continue.`);
      window.history.replaceState(null, '', `/products/${encodeURIComponent(created.productId)}/setup`);
    } catch (err) {
      if (mounted.current) setError(apiErrorMessage(err, 'Failed to create Product.'));
    } finally {
      if (mounted.current) setSubmitting(false);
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
    if (!product || selectedFiles.length === 0 || uploading) return;
    setUploading(true);
    setUploadError(null);
    setSuccess(null);
    try {
      await uploadProductImages(product.productId, selectedFiles);
      if (!mounted.current) return;
      setSelectedFiles([]);
      await refreshImages(product.productId);
      if (mounted.current) setSuccess('Reference images uploaded. Embeddings are being generated by the AI worker.');
    } catch (err) {
      if (mounted.current) setUploadError(apiErrorMessage(err, 'Image upload failed. The Product was kept; you can try again.'));
    } finally {
      if (mounted.current) setUploading(false);
    }
  };

  const selectThumbnail = async (image: ProductImageResponse) => {
    if (!product || image.thumbnail || thumbnailBusy) return;
    setThumbnailBusy(image.productImageId);
    setUploadError(null);
    try {
      await setProductThumbnail(product.productId, image.productImageId);
      await refreshImages(product.productId);
      if (mounted.current) setSuccess('Thumbnail updated.');
    } catch (err) {
      if (mounted.current) setUploadError(apiErrorMessage(err, 'Failed to update thumbnail.'));
    } finally {
      if (mounted.current) setThumbnailBusy(null);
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

  if (loading) return <div className="min-h-screen bg-lt-bg"><Navbar /><p role="status" className="pt-32 text-center text-lt-muted">Loading Product registration...</p></div>;

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5 max-w-6xl mx-auto">
        <Link to="/products" className="inline-flex items-center gap-2 text-[#e8702a] text-sm"><ArrowLeft className="w-4 h-4" /> Back to Product Catalog</Link>
        <div className="mt-6 mb-9">
          <SectionLabel className="mb-4">Product Catalog</SectionLabel>
          <h1 className="font-space text-3xl sm:text-4xl font-semibold text-lt-text">{product ? 'Reference images & recognition' : 'Register a new SKU'}</h1>
          <p className="mt-3 text-lt-muted max-w-2xl">Create the Product first, then upload multiple reference images and wait for real DINOv2 embeddings.</p>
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
              <button type="submit" disabled={submitting || catalogLoading} className="mt-7 bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium disabled:opacity-40">{submitting ? 'Creating Product...' : 'Create Product & Continue'}</button>
            </fieldset>
          </form>
        ) : (
          <div className="space-y-6">
            <section className="lt-card p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div><p className="text-xs uppercase tracking-[0.18em] text-lt-dim">{product.skuCode}</p><h2 className="text-2xl font-medium text-lt-text mt-1">{product.productName}</h2><p className="text-sm text-lt-muted mt-1">{product.brandName || 'No brand'} · {product.categoryName || 'No category'}</p></div>
              <div className={`inline-flex items-center gap-2 rounded-full px-4 py-2 text-sm font-medium ${readyCount === activeImages.length && readyCount > 0 ? 'bg-green-100 text-green-700' : hasProcessing ? 'bg-amber-100 text-amber-700' : 'bg-lt-elevated text-lt-muted'}`}>
                {readyCount === activeImages.length && readyCount > 0 ? <CheckCircle2 className="w-4 h-4" /> : hasProcessing ? <LoaderCircle className="w-4 h-4 animate-spin" /> : <AlertTriangle className="w-4 h-4" />}{recognitionLabel}
              </div>
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">2</span><h2 className="text-xl font-medium text-lt-text">Reference images</h2></div>
              <p className="text-sm text-lt-muted mb-6">Choose multiple clear product images. PNG, JPEG, GIF, or BMP; maximum 1 MB per image. The Product remains available if an upload fails.</p>
              <label className="block border-2 border-dashed border-lt-border hover:border-[#e8702a]/50 rounded-2xl p-7 text-center cursor-pointer transition-colors">
                <ImagePlus className="w-8 h-8 text-[#e8702a] mx-auto mb-3" /><span className="text-lt-text font-medium">Choose reference images</span><span className="block text-sm text-lt-muted mt-1">You can select multiple files</span>
                <input className="sr-only" type="file" multiple accept="image/png,image/jpeg,image/gif,image/bmp" onChange={chooseFiles} />
              </label>
              {selectedFiles.length > 0 && <div className="mt-5"><div className="grid grid-cols-2 sm:grid-cols-4 gap-3">{selectedFiles.map((file, index) => <div key={`${file.name}-${file.lastModified}`} className="rounded-xl border border-lt-border bg-lt-elevated p-2"><img src={previewUrls[index]} alt={`Preview ${file.name}`} className="w-full h-28 object-contain rounded-lg" /><p className="mt-2 text-xs text-lt-muted truncate">{file.name}</p></div>)}</div><div className="flex gap-3 mt-4"><button type="button" disabled={uploading} onClick={upload} className="inline-flex items-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white px-5 py-2.5 rounded-full font-medium disabled:opacity-40"><Upload className="w-4 h-4" />{uploading ? 'Uploading...' : `Upload ${selectedFiles.length} image${selectedFiles.length === 1 ? '' : 's'}`}</button><button type="button" disabled={uploading} onClick={() => setSelectedFiles([])} className="px-4 py-2.5 rounded-full border border-lt-border text-lt-muted">Clear</button></div></div>}
              {uploadError && <p role="alert" className="mt-4 text-sm text-red-600">{uploadError}</p>}
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center justify-between gap-4 mb-5"><div className="flex items-center gap-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">3</span><h2 className="text-xl font-medium text-lt-text">Embedding lifecycle</h2></div>{refreshing && <span role="status" className="text-xs text-lt-muted">Refreshing...</span>}</div>
              {images.length === 0 ? <p className="text-sm text-lt-muted">No reference images yet. Upload images above to start embedding generation.</p> : <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">{images.map(image => {
                const embedding = latestEmbedding(embeddings[image.productImageId]);
                const status = embedding?.status || 'PROCESSING';
                return <article key={image.productImageId} className="rounded-2xl border border-lt-border bg-lt-elevated overflow-hidden"><div className="relative bg-white/60"><MediaImage src={image.imageUrl} alt={image.originalFileName || 'Product reference'} className="w-full h-44 object-contain" />{image.thumbnail && <span className="absolute top-2 right-2 inline-flex items-center gap-1 bg-[#0F1115] text-white text-[10px] px-2 py-1 rounded-full"><Star className="w-3 h-3" /> Thumbnail</span>}</div><div className="p-4"><p className="text-sm text-lt-text truncate">{image.originalFileName || image.productImageId}</p><div className={`mt-3 inline-flex items-center gap-1.5 text-xs font-semibold ${status === 'READY' ? 'text-green-700' : status === 'FAILED' ? 'text-red-600' : status === 'INACTIVE' ? 'text-lt-dim' : 'text-amber-700'}`}>{status === 'READY' ? <CheckCircle2 className="w-4 h-4" /> : status === 'FAILED' ? <AlertTriangle className="w-4 h-4" /> : <LoaderCircle className={`w-4 h-4 ${status === 'PROCESSING' ? 'animate-spin' : ''}`} />}{status}</div><div className="flex flex-wrap gap-2 mt-4"><button type="button" disabled={image.thumbnail || image.status !== 'ACTIVE' || thumbnailBusy !== null} onClick={() => selectThumbnail(image)} className="text-xs px-3 py-2 rounded-full border border-lt-border text-lt-text disabled:opacity-40">{thumbnailBusy === image.productImageId ? 'Saving...' : image.thumbnail ? 'Current thumbnail' : 'Set thumbnail'}</button>{status === 'FAILED' && embedding && <button type="button" disabled={retrying !== null} onClick={() => retry(image, embedding)} className="inline-flex items-center gap-1 text-xs px-3 py-2 rounded-full bg-red-50 text-red-700 disabled:opacity-40"><RotateCcw className="w-3 h-3" />{retrying === embedding.embeddingId ? 'Retrying...' : 'Retry embedding'}</button>}</div></div></article>;
              })}</div>}
            </section>

            <div className="flex flex-wrap items-center gap-4"><Link to="/products" className="bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium">View Product in Catalog</Link>{readyCount === 0 && <span className="text-sm text-lt-muted">Catalog will show Recognition Ready only after a real embedding reaches READY.</span>}</div>
          </div>
        )}
      </main>
    </div>
  );
}
