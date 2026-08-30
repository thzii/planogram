import React, { useState } from 'react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { products } from '../data/products';

const Products: React.FC = () => {
  const [filter, setFilter] = useState<'ALL' | 'KNOWN' | 'UNKNOWN'>('ALL');
  const [search, setSearch] = useState('');

  const filteredProducts = products.filter((product) => {
    const matchesFilter = filter === 'ALL' || product.status === filter;
    const matchesSearch = product.name.toLowerCase().includes(search.toLowerCase()) ||
                         product.sku.toLowerCase().includes(search.toLowerCase()) ||
                         product.category.toLowerCase().includes(search.toLowerCase());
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
              Products recognized by PLANORA.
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
              {(['ALL', 'KNOWN', 'UNKNOWN'] as const).map((f) => (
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
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-4">
            {filteredProducts.map((product) => (
              <div
                key={product.id}
                className="lt-card lt-card-link p-5"
              >
                <div className="flex items-center justify-between mb-4">
                  <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">
                    {product.id}
                  </span>
                  <span
                    className={`text-[8px] tracking-wider uppercase font-semibold px-2 py-0.5 rounded-full ${
                      product.status === 'KNOWN'
                        ? 'text-[#3D8B41] bg-[#3D8B41]/10'
                        : 'text-lt-muted bg-lt-elevated'
                    }`}
                  >
                    {product.status}
                  </span>
                </div>

                <h3 className="text-lt-text font-medium text-lg mb-2">
                  {product.name}
                </h3>

                <div className="space-y-2 pt-4 border-t border-lt-border">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-lt-dim">SKU</span>
                    <span className="text-lt-muted font-mono">{product.sku}</span>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-lt-dim">Category</span>
                    <span className="text-lt-text font-medium">{product.category}</span>
                  </div>
                </div>
              </div>
            ))}
          </div>

          {filteredProducts.length === 0 && (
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
