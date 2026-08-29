import React from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { planograms } from '../data/planograms';
import { products } from '../data/products';

const PlanogramDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const planogram = planograms.find((p) => p.id === id);

  if (!planogram) {
    return (
      <div className="min-h-screen bg-[#08090B] flex items-center justify-center">
        <div className="text-center">
          <p className="text-white/50">Planogram not found</p>
          <Link to="/planograms" className="text-[#B8FF5A] mt-4 inline-block">
            Back to Planograms
          </Link>
        </div>
      </div>
    );
  }

  const handleAnalyze = () => {
    navigate('/analyze');
  };

  // Group products by row
  const rows = Array.from({ length: planogram.rows }, (_, rowIndex) => {
    const rowProducts = planogram.products.filter((p) => p.row === rowIndex + 1);
    return {
      row: rowIndex + 1,
      products: rowProducts,
    };
  });

  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-8">
            <div className="mb-6">
              <Link
                to="/planograms"
                className="inline-flex items-center gap-2 text-white/50 hover:text-white text-sm transition-colors"
              >
                ← Back to Planograms
              </Link>
            </div>

            <SectionLabel className="mb-4">Planogram #{planogram.id}</SectionLabel>
            <div className="flex items-center gap-4">
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
                {planogram.name}
              </h1>
              {planogram.status === 'ACTIVE' && (
                <span className="text-[10px] tracking-wider uppercase font-medium text-[#B8FF5A]">
                  Active
                </span>
              )}
            </div>
          </div>

          {/* Planogram Info */}
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-12">
            <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
              <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-2">
                Category
              </span>
              <span className="text-white font-medium">{planogram.category}</span>
            </div>
            <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
              <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-2">
                Rows
              </span>
              <span className="text-white font-medium">{planogram.rows}</span>
            </div>
            <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
              <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-2">
                Columns
              </span>
              <span className="text-white font-medium">{planogram.columns}</span>
            </div>
            <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
              <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-2">
                Products
              </span>
              <span className="text-white font-medium">{planogram.totalProducts}</span>
            </div>
          </div>

          {/* Expected Shelf Layout */}
          <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 mb-8">
            <SectionLabel className="mb-6">Expected Shelf Layout</SectionLabel>

            <div className="space-y-4">
              {rows.map((row) => (
                <div key={row.row}>
                  <div className="flex items-center gap-4 mb-2">
                    <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium w-16">
                      ROW {String(row.row).padStart(2, '0')}
                    </span>
                  </div>
                  <div className="grid gap-2" style={{ gridTemplateColumns: `repeat(${planogram.columns}, 1fr)` }}>
                    {Array.from({ length: planogram.columns }).map((_, colIndex) => {
                      const product = row.products.find((p) => p.column === colIndex + 1);
                      const productInfo = product ? products.find((p) => p.id === product.productId) : null;

                      return (
                        <div
                          key={colIndex}
                          className="aspect-square bg-[#111317] border border-white/[0.06] rounded-lg p-2 flex flex-col items-center justify-center hover:border-[#B8FF5A]/30 transition-colors"
                        >
                          {productInfo ? (
                            <>
                              <span className="text-[#B8FF5A] text-xs font-mono mb-1">
                                {String.fromCharCode(65 + (colIndex % 6))}
                              </span>
                              <span className="text-white/70 text-[10px] text-center leading-tight">
                                {productInfo.name.split(' ')[0]}
                              </span>
                            </>
                          ) : (
                            <span className="text-white/20 text-xs">—</span>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Actions */}
          <div className="flex gap-4">
            <button
              onClick={handleAnalyze}
              className="bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/30 focus:outline-none"
            >
              Analyze Shelf
            </button>
            <Link
              to="/history"
              className="bg-[#0D0F12] border border-white/[0.06] text-white/70 hover:text-white hover:border-white/[0.12] text-sm font-medium px-6 py-3 rounded-full transition-colors"
            >
              View History
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

export default PlanogramDetail;
