import React, { useState, useEffect } from 'react';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { apiErrorMessage } from '../api/errors';

const Products: React.FC = () => {
  const [filter, setFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [search, setSearch] = useState('');
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    fetchProducts(controller.signal).then(data => {
      if (!controller.signal.aborted) setProducts(data);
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
          <div className="mb-12">
            <SectionLabel className="mb-4">Product Catalog</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Product catalog.
            </h1>
          </div>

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
                {product.referenceImageUrl && <MediaImage src={product.referenceImageUrl} alt={product.productName || 'Product reference'} className="w-full h-28 object-contain mb-3" />}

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

export default Products;
