import React, { useState, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { CheckCircle2, ImagePlus, LoaderCircle, Settings } from 'lucide-react';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { fetchProductImageEmbeddings, fetchProductImages, fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';

type RecognitionState = { status: 'READY' | 'PROCESSING' | 'FAILED' | 'NEEDS_IMAGES' | 'INACTIVE' | 'UNKNOWN'; ready: number; total: number };

const Products: React.FC = () => {
  const { user } = useAuth();
  const location = useLocation();
  const deletionNotice = typeof (location.state as { notice?: unknown } | null)?.notice === 'string'
    ? (location.state as { notice: string }).notice
    : null;
  const [filter, setFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [search, setSearch] = useState('');
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [recognition, setRecognition] = useState<Record<string, RecognitionState>>({});

  useEffect(() => {
    const controller = new AbortController();
    fetchProducts(controller.signal).then(async data => {
      if (controller.signal.aborted) return;
      setProducts(data);
      const states = await Promise.all(data.map(async product => {
        if (product.isActive === false) {
          return [product.productId, { status: 'INACTIVE', ready: 0, total: 0 }] as const;
        }
        try {
          const images = (await fetchProductImages(product.productId, controller.signal)).filter(image => image.status === 'ACTIVE');
          if (images.length === 0) return [product.productId, { status: 'NEEDS_IMAGES', ready: 0, total: 0 }] as const;
          const embeddings = await Promise.all(images.map(image => fetchProductImageEmbeddings(product.productId, image.productImageId, controller.signal)));
          const statuses = embeddings.map(items => items.at(-1)?.status);
          const ready = statuses.filter(status => status === 'READY').length;
          const status: RecognitionState['status'] = ready > 0 ? 'READY'
            : statuses.some(value => value === 'PROCESSING' || value === undefined) ? 'PROCESSING' : 'FAILED';
          return [product.productId, { status, ready, total: images.length }] as const;
        } catch {
          return [product.productId, { status: 'UNKNOWN', ready: 0, total: 0 }] as const;
        }
      }));
      if (!controller.signal.aborted) setRecognition(Object.fromEntries(states));
    }).catch(err => {
      if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load products.'));
    }).finally(() => {
      if (!controller.signal.aborted) setLoading(false);
    });
    return () => controller.abort();
  }, []);

  const filteredProducts = products.filter((product) => {
    const matchesFilter = filter === 'ALL' || (filter === 'ACTIVE' ? product.isActive === true : product.isActive === false);
    const matchesSearch = [product.productName, product.skuCode, product.categoryName].some(value =>
      value?.toLowerCase().includes(search.toLowerCase()));
    return matchesFilter && matchesSearch;
  });

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12 flex flex-col sm:flex-row sm:items-end sm:justify-between gap-6">
            <div>
              <SectionLabel className="mb-4">Product Catalog</SectionLabel>
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>Product catalog.</h1>
              <p className="mt-3 text-lt-muted">Register SKUs, reference images, and recognition embeddings.</p>
            </div>
            {user?.role === 'ADMIN' && <Link to="/products/new" className="inline-flex items-center justify-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white font-medium px-6 py-3 rounded-full transition-colors"><ImagePlus className="w-4 h-4" /> Add Product</Link>}
          </div>

          {deletionNotice && <p role="status" className="mb-6 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700">{deletionNotice}</p>}

          {/* Filters and Search */}
          <div className="flex flex-col sm:flex-row gap-4 mb-8">
            {/* Search */}
            <div className="flex-1">
              <input
                type="text"
                placeholder="Search products..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full bg-lt-surface border border-lt-border rounded-xl px-4 py-3 text-lt-text text-sm placeholder:text-lt-dim focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10 transition-all"
              />
            </div>

            {/* Filters */}
            <div className="flex gap-2">
              {(['ALL', 'ACTIVE', 'INACTIVE'] as const).map((f) => (
                <button
                  key={f}
                  onClick={() => setFilter(f)}
                  className={`px-4 py-2 rounded-full text-xs font-medium transition-all ${
                    filter === f
                      ? 'bg-[#e8702a] text-white shadow-sm'
                      : 'bg-lt-surface text-lt-muted hover:text-lt-text border border-lt-border hover:border-lt-border-strong'
                  }`}
                >
                  {f}
                </button>
              ))}
            </div>
          </div>

          {/* Products Grid */}
          {loading && <p className="text-lt-muted py-8">Loading products...</p>}
          {error && <p role="alert" className="text-red-600 py-8">{error}</p>}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-4">
            {filteredProducts.map((product) => (
              <div
                key={product.productId}
                className="lt-card lt-card-link p-5"
              >
                <div className="flex items-center justify-between mb-4">
                  <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">
                    {product.productId}
                  </span>
                  <span
                    className={`text-[8px] tracking-wider uppercase font-semibold px-2 py-0.5 rounded-full ${
                      product.isActive === true
                        ? 'text-[#3D8B41] bg-[#3D8B41]/10'
                        : 'text-lt-muted bg-lt-elevated'
                    }`}
                  >
                    {product.isActive === null ? 'NOT PROVIDED' : product.isActive ? 'ACTIVE' : 'INACTIVE'}
                  </span>
                </div>

                <h3 className="text-lt-text font-medium text-lg mb-2">
                  {product.productName || product.productId}
                </h3>
                {(product.thumbnailUrl || product.referenceImageUrl) && <MediaImage src={product.thumbnailUrl || product.referenceImageUrl!} alt={product.productName || 'Product reference'} className="w-full h-28 object-contain mb-3" />}

                <RecognitionBadge state={recognition[product.productId]} />

                <div className="space-y-2 pt-4 border-t border-lt-border">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-lt-dim">SKU</span>
                    <span className="text-lt-muted font-mono">{product.skuCode ?? '—'}</span>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-lt-dim">Category</span>
                    <span className="text-lt-text font-medium">{product.categoryName ?? '—'}</span>
                  </div>
                </div>
                {user?.role === 'ADMIN' && <Link to={`/products/${encodeURIComponent(product.productId)}/setup`} className="mt-4 inline-flex items-center gap-1.5 text-xs font-medium text-[#e8702a]"><Settings className="w-3.5 h-3.5" /> Manage Product</Link>}
              </div>
            ))}
          </div>

          {!loading && !error && filteredProducts.length === 0 && (
            <div className="text-center py-12">
              <p className="text-lt-muted">No products found matching your criteria.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

function RecognitionBadge({ state }: { state?: RecognitionState }) {
  if (!state) return <div className="mb-4 inline-flex items-center gap-1.5 text-xs text-lt-muted"><LoaderCircle className="w-3.5 h-3.5 animate-spin" /> Checking recognition...</div>;
  const ready = state.status === 'READY';
  const processing = state.status === 'PROCESSING';
  const label = ready ? `Recognition ready (${state.ready}/${state.total})`
    : processing ? 'Embedding processing'
      : state.status === 'FAILED' ? 'Embedding failed'
        : state.status === 'INACTIVE' ? 'Recognition disabled'
        : state.status === 'NEEDS_IMAGES' ? 'Reference images required' : 'Recognition status unavailable';
  return <div className={`mb-4 inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[10px] font-semibold uppercase tracking-wide ${ready ? 'bg-green-100 text-green-700' : processing ? 'bg-amber-100 text-amber-700' : 'bg-lt-elevated text-lt-muted'}`}>{ready ? <CheckCircle2 className="w-3.5 h-3.5" /> : processing ? <LoaderCircle className="w-3.5 h-3.5 animate-spin" /> : null}{label}</div>;
}

export default Products;
