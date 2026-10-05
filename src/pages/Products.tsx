import axios from 'axios';
import React, { useEffect, useRef, useState } from 'react';
import {
  getBrands,
  getCategories,
  getSubCategories,
  type BrandResponse,
  type CategoryResponse,
  type SubCategoryResponse,
} from '../api/masterData';
import { uploadMedia } from '../api/media';
import {
  createProduct,
  getProducts,
  type CreateProductRequest,
  type ProductResponse,
} from '../api/products';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

const MIN_REFERENCE_IMAGES = 3;
const MAX_REFERENCE_IMAGES = 8;

interface SelectedImage {
  file: File;
  key: string;
  previewUrl: string;
}

const emptyForm = {
  skuCode: '',
  itemCode: '',
  productName: '',
  brandId: '',
  categoryId: '',
  subCategoryId: '',
};

const errorMessage = (error: unknown): string => {
  if (axios.isAxiosError(error)) {
    const message = error.response?.data?.message;
    if (typeof message === 'string' && message.trim()) return message;
  }
  return error instanceof Error ? error.message : 'Unexpected error';
};

const Products: React.FC = () => {
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [brands, setBrands] = useState<BrandResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [subCategories, setSubCategories] = useState<SubCategoryResponse[]>([]);
  const [search, setSearch] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [images, setImages] = useState<SelectedImage[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const imagesRef = useRef(images);

  useEffect(() => {
    imagesRef.current = images;
  }, [images]);

  const refreshProducts = async () => {
    setProducts(await getProducts());
  };

  useEffect(() => {
    const load = async () => {
      setLoading(true);
      setError(null);
      try {
        const [productData, brandData, categoryData] = await Promise.all([
          getProducts(),
          getBrands(),
          getCategories(),
        ]);
        setProducts(productData);
        setBrands(brandData.filter((item) => item.isActive));
        setCategories(categoryData.filter((item) => item.isActive));
      } catch (loadError) {
        setError(`Could not load product catalog: ${errorMessage(loadError)}`);
      } finally {
        setLoading(false);
      }
    };
    void load();

    return () => {
      imagesRef.current.forEach((image) => URL.revokeObjectURL(image.previewUrl));
    };
  }, []);

  const handleCategoryChange = async (categoryId: string) => {
    setForm((current) => ({ ...current, categoryId, subCategoryId: '' }));
    setSubCategories([]);
    if (!categoryId) return;

    try {
      const data = await getSubCategories(categoryId);
      setSubCategories(data.filter((item) => item.isActive));
    } catch (loadError) {
      setError(`Could not load subcategories: ${errorMessage(loadError)}`);
    }
  };

  const handleFiles = (files: FileList | null) => {
    if (!files) return;
    setError(null);

    const incoming = Array.from(files);
    if (incoming.some((file) => !file.type.startsWith('image/'))) {
      setError('Only image files can be used as product references.');
      return;
    }

    setImages((current) => {
      const existingKeys = new Set(current.map((image) => image.key));
      const additions = incoming
        .map((file) => ({
          file,
          key: `${file.name}:${file.size}:${file.lastModified}:${file.type}`,
        }))
        .filter((item) => {
          if (existingKeys.has(item.key)) return false;
          existingKeys.add(item.key);
          return true;
        });

      if (current.length + additions.length > MAX_REFERENCE_IMAGES) {
        setError(`Choose at most ${MAX_REFERENCE_IMAGES} reference images.`);
        return current;
      }

      return [
        ...current,
        ...additions.map((item) => ({
          ...item,
          previewUrl: URL.createObjectURL(item.file),
        })),
      ];
    });
  };

  const removeImage = (key: string) => {
    setImages((current) => {
      const removed = current.find((image) => image.key === key);
      if (removed) URL.revokeObjectURL(removed.previewUrl);
      return current.filter((image) => image.key !== key);
    });
  };

  const resetForm = () => {
    images.forEach((image) => URL.revokeObjectURL(image.previewUrl));
    setImages([]);
    setForm(emptyForm);
    setSubCategories([]);
  };

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    setSuccess(null);

    if (images.length < MIN_REFERENCE_IMAGES || images.length > MAX_REFERENCE_IMAGES) {
      setError(`Choose between ${MIN_REFERENCE_IMAGES} and ${MAX_REFERENCE_IMAGES} reference images.`);
      return;
    }

    setSubmitting(true);
    try {
      const referenceImageUrls = await Promise.all(
        images.map((image) => uploadMedia(image.file, 'PRODUCT_REFERENCE')),
      );
      const request: CreateProductRequest = {
        ...form,
        skuCode: form.skuCode.trim() || undefined,
        itemCode: form.itemCode.trim() || undefined,
        subCategoryId: form.subCategoryId || undefined,
        referenceImageUrls,
        isActive: true,
      };
      await createProduct(request);
      await refreshProducts();
      resetForm();
      setShowForm(false);
      setSuccess('Product created with all reference images.');
    } catch (submitError) {
      setError(`Product creation failed: ${errorMessage(submitError)}`);
    } finally {
      setSubmitting(false);
    }
  };

  const normalizedSearch = search.trim().toLowerCase();
  const filteredProducts = products.filter((product) =>
    [product.productName, product.skuCode, product.categoryName, product.brandName]
      .filter((value): value is string => Boolean(value))
      .some((value) => value.toLowerCase().includes(normalizedSearch)),
  );

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          <div className="mb-8 flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <SectionLabel className="mb-4">Product Catalog</SectionLabel>
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
                Products recognized by PLANORA.
              </h1>
            </div>
            <button type="button" onClick={() => setShowForm((value) => !value)} className="rounded-xl bg-[#e8702a] px-5 py-3 text-sm font-semibold text-white shadow-sm hover:bg-[#d96422]">
              {showForm ? 'Close form' : 'Add Product'}
            </button>
          </div>

          {error && <div className="mb-5 rounded-xl border border-red-300 bg-red-50 p-4 text-sm text-red-700">{error}</div>}
          {success && <div className="mb-5 rounded-xl border border-green-300 bg-green-50 p-4 text-sm text-green-700">{success}</div>}

          {showForm && (
            <form onSubmit={handleSubmit} className="lt-card mb-8 p-5 sm:p-7">
              <h2 className="mb-5 text-xl font-semibold text-lt-text">Register product</h2>
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                <label className="text-sm text-lt-muted">
                  <span className="mb-1.5 block">SKU code <span className="text-lt-dim">(optional)</span></span>
                  <input value={form.skuCode} onChange={(event) => setForm({ ...form, skuCode: event.target.value })} placeholder="Generated automatically if empty" className="w-full rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm text-lt-text" />
                </label>
                <label className="text-sm text-lt-muted">
                  <span className="mb-1.5 block">Item code <span className="text-lt-dim">(optional)</span></span>
                  <input value={form.itemCode} onChange={(event) => setForm({ ...form, itemCode: event.target.value })} placeholder="Barcode or internal catalog code" className="w-full rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm text-lt-text" />
                </label>
                <input required value={form.productName} onChange={(event) => setForm({ ...form, productName: event.target.value })} placeholder="Product name" className="rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm" />
                <select required value={form.brandId} onChange={(event) => setForm({ ...form, brandId: event.target.value })} className="rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm">
                  <option value="">Select brand</option>
                  {brands.map((brand) => <option key={brand.brandId} value={brand.brandId}>{brand.brandName}</option>)}
                </select>
                <select required value={form.categoryId} onChange={(event) => void handleCategoryChange(event.target.value)} className="rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm">
                  <option value="">Select category</option>
                  {categories.map((category) => <option key={category.categoryId} value={category.categoryId}>{category.categoryName}</option>)}
                </select>
                <select value={form.subCategoryId} disabled={!form.categoryId} onChange={(event) => setForm({ ...form, subCategoryId: event.target.value })} className="rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm disabled:opacity-50">
                  <option value="">No subcategory</option>
                  {subCategories.map((subCategory) => <option key={subCategory.subCategoryId} value={subCategory.subCategoryId}>{subCategory.subCategoryName}</option>)}
                </select>
              </div>

              <div className="mt-6">
                <div className="mb-3 flex items-center justify-between">
                  <label htmlFor="reference-images" className="text-sm font-semibold text-lt-text">Reference images (3–8)</label>
                  <span className="text-xs text-lt-muted">{images.length}/{MAX_REFERENCE_IMAGES} selected · 5 recommended</span>
                </div>
                <input
                  id="reference-images"
                  type="file"
                  accept="image/*"
                  multiple
                  disabled={images.length >= MAX_REFERENCE_IMAGES}
                  onChange={(event) => {
                    handleFiles(event.target.files);
                    event.target.value = '';
                  }}
                  className="block w-full rounded-xl border border-dashed border-lt-border p-4 text-sm text-lt-muted"
                />
                {images.length > 0 && (
                  <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-8">
                    {images.map((image) => (
                      <div key={image.key} className="relative overflow-hidden rounded-xl border border-lt-border bg-lt-surface">
                        <img src={image.previewUrl} alt={image.file.name} className="aspect-square w-full object-cover" />
                        <button type="button" onClick={() => removeImage(image.key)} className="absolute right-1 top-1 rounded-full bg-black/70 px-2 py-1 text-xs text-white" aria-label={`Remove ${image.file.name}`}>×</button>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <button type="submit" disabled={submitting || images.length < MIN_REFERENCE_IMAGES} className="mt-6 rounded-xl bg-[#e8702a] px-5 py-3 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">
                {submitting ? 'Uploading and creating…' : 'Create Product'}
              </button>
            </form>
          )}

          <input type="search" placeholder="Search by product, SKU, brand or category…" value={search} onChange={(event) => setSearch(event.target.value)} className="mb-8 w-full rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm text-lt-text" />

          {loading ? (
            <p className="py-12 text-center text-lt-muted">Loading products…</p>
          ) : (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
              {filteredProducts.map((product) => {
                const references = product.referenceImages ?? [];
                const thumbnail = references[0]?.imageUrl ?? product.referenceImageUrl;
                return (
                  <article key={product.productId} className="lt-card lt-card-link overflow-hidden">
                    {thumbnail ? <img src={thumbnail} alt={product.productName} className="aspect-[4/3] w-full object-cover" /> : <div className="flex aspect-[4/3] items-center justify-center bg-lt-elevated text-sm text-lt-dim">No image</div>}
                    <div className="p-5">
                      <p className="mb-2 text-[10px] font-medium uppercase tracking-[0.2em] text-lt-dim">{product.skuCode}</p>
                      <h2 className="mb-4 text-lg font-medium text-lt-text">{product.productName}</h2>
                      <div className="space-y-2 border-t border-lt-border pt-4 text-sm">
                        <p className="flex justify-between gap-3"><span className="text-lt-dim">Brand</span><span className="text-right text-lt-text">{product.brandName}</span></p>
                        <p className="flex justify-between gap-3"><span className="text-lt-dim">Category</span><span className="text-right text-lt-text">{product.categoryName}</span></p>
                        <p className="flex justify-between gap-3"><span className="text-lt-dim">References</span><span className="text-right text-lt-text">{references.length || (thumbnail ? 1 : 0)} images</span></p>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          )}

          {!loading && filteredProducts.length === 0 && <p className="py-12 text-center text-lt-muted">No products found.</p>}
        </div>
      </main>
    </div>
  );
};

export default Products;
