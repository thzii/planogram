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
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Product Catalog</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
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
                className="w-full bg-[#0D0F12] border border-white/[0.06] rounded-xl px-4 py-3 text-white text-sm placeholder:text-white/30 focus:outline-none focus:border-[#B8FF5A]/30 transition-colors"
              />
            </div>

            {/* Filters */}
            <div className="flex gap-2">
              {(['ALL', 'KNOWN', 'UNKNOWN'] as const).map((f) => (
                <button
                  key={f}
                  onClick={() => setFilter(f)}
                  className={`px-4 py-2 rounded-full text-xs font-medium transition-colors ${
                    filter === f
                      ? 'bg-[#B8FF5A] text-black'
                      : 'bg-[#0D0F12] text-white/50 hover:text-white border border-white/[0.06]'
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
                className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5 hover:border-white/[0.12] transition-colors"
              >
                <div className="flex items-center justify-between mb-4">
                  <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium">
                    {product.id}
                  </span>
                  <span
                    className={`text-[8px] tracking-wider uppercase font-medium ${
                      product.status === 'KNOWN' ? 'text-[#B8FF5A]' : 'text-white/40'
                    }`}
                  >
                    {product.status}
                  </span>
                </div>

                <h3 className="text-white font-medium text-lg mb-2">
                  {product.name}
                </h3>

                <div className="space-y-2 pt-4 border-t border-white/[0.06]">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-white/40">SKU</span>
                    <span className="text-white/70 font-mono">{product.sku}</span>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-white/40">Category</span>
                    <span className="text-white">{product.category}</span>
                  </div>
                </div>
              </div>
            ))}
          </div>

          {filteredProducts.length === 0 && (
            <div className="text-center py-12">
              <p className="text-white/40">No products found matching your criteria.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default Products;
