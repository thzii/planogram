import React, { useEffect, useState } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { fetchPlanogram } from '../api/planograms';
import type { Planogram } from '../data/planograms';

const PlanogramDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const [planogram, setPlanogram] = useState<Planogram | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!id) {
      return;
    }

    fetchPlanogram(id)
      .then((data) => {
        setPlanogram(data);
      })
      .catch((requestError: unknown) => {
        if (axios.isAxiosError(requestError) && requestError.response?.status === 404) {
          setError('Planogram not found');
        } else {
          setError('Failed to load planogram');
        }
      })
      .finally(() => setLoading(false));
  }, [id]);

  if (!id) {
    return (
      <div className="min-h-screen bg-lt-bg flex items-center justify-center">
        <div className="text-center">
          <p className="text-lt-muted">Planogram not found</p>
          <Link to="/planograms" className="text-[#e8702a] mt-4 inline-block font-medium">
            Back to Planograms
          </Link>
        </div>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-lt-bg flex items-center justify-center">
        <p className="text-lt-muted">Loading...</p>
      </div>
    );
  }

  if (error || !planogram) {
    return (
      <div className="min-h-screen bg-lt-bg flex items-center justify-center">
        <div className="text-center">
          <p className="text-lt-muted">{error ?? 'Planogram not found'}</p>
          <Link to="/planograms" className="text-[#e8702a] mt-4 inline-block font-medium">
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
  // Backend expectedRow/expectedOrder are 1-based and the API mapper preserves
  // that convention in the frontend domain model.
  const shelfRows = Array.from({ length: planogram.rows }, (_, rowIndex) => {
    const rowProducts = planogram.products.filter((p) => p.row === rowIndex + 1);
    return {
      row: rowIndex + 1,
      products: rowProducts,
    };
  });

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-8">
            <div className="mb-6">
              <Link
                to="/planograms"
                className="inline-flex items-center gap-2 text-lt-muted hover:text-lt-text text-sm transition-colors font-medium"
              >
                ← Back to Planograms
              </Link>
            </div>

            <SectionLabel className="mb-4">Planogram #{planogram.id}</SectionLabel>
            <div className="flex items-center gap-4">
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
                {planogram.name}
              </h1>
              {planogram.status === 'ACTIVE' && (
                <span className="text-[10px] tracking-wider uppercase font-semibold text-[#3D8B41] bg-[#3D8B41]/10 px-2.5 py-1 rounded-full">
                  Active
                </span>
              )}
            </div>
          </div>

          {/* Planogram Info */}
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-12">
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Category
              </span>
              <span className="text-lt-text font-medium">{planogram.category ?? '—'}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Rows
              </span>
              <span className="text-lt-text font-medium">{planogram.rows}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Columns
              </span>
              <span className="text-lt-text font-medium">{planogram.columns}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Products
              </span>
              <span className="text-lt-text font-medium">{planogram.totalProducts}</span>
            </div>
          </div>

          {/* Expected Shelf Layout */}
          <div className="lt-card p-6 mb-8">
            <SectionLabel className="mb-6">Expected Shelf Layout</SectionLabel>

            {planogram.rows === 0 || planogram.columns === 0 ? (
              <p className="text-lt-muted text-sm py-8 text-center">
                This planogram does not have a valid shelf layout yet.
              </p>
            ) : (
            <div className="space-y-4">
              {shelfRows.map((row) => (
                <div key={row.row}>
                  <div className="flex items-center gap-4 mb-2">
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium w-16">
                      ROW {String(row.row).padStart(2, '0')}
                    </span>
                  </div>
                  <div className="grid gap-2" style={{ gridTemplateColumns: `repeat(${planogram.columns}, 1fr)` }}>
                    {Array.from({ length: planogram.columns }).map((_, colIndex) => {
                      const product = row.products.find((p) => p.column === colIndex + 1);

                      return (
                        <div
                          key={colIndex}
                          className="aspect-square bg-lt-elevated border border-lt-border rounded-lg p-2 flex flex-col items-center justify-center hover:border-[#3D8B41]/40 hover:bg-[#3D8B41]/5 transition-colors"
                        >
                          {product ? (
                            <>
                              <span className="text-[#3D8B41] text-xs font-mono mb-1">
                                {product.skuCode ?? product.productId.slice(0, 6)}
                              </span>
                              <span className="text-lt-muted text-[10px] text-center leading-tight">
                                {product.productName ?? product.productId}
                              </span>
                            </>
                          ) : (
                            <span className="text-lt-dim text-xs">—</span>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              ))}
            </div>
            )}
          </div>

          {/* Actions */}
          <div className="flex gap-4">
            <button
              onClick={handleAnalyze}
              className="bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/25 focus:outline-none"
            >
              Analyze Shelf
            </button>
            <Link
              to="/history"
              className="lt-card bg-lt-surface text-lt-muted hover:text-lt-text text-sm font-medium px-6 py-3 rounded-full transition-colors flex items-center"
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
