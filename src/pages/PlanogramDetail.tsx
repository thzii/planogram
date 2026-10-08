import React, { useEffect, useState } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { fetchPlanogram } from '../api/planograms';
import type { PlanogramResponse } from '../api/planograms';
import { apiErrorMessage } from '../api/errors';

const PlanogramDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [loadedId, setLoadedId] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    if (!id) {
      return () => controller.abort();
    }
    fetchPlanogram(id, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setPlanogram(data);
          setError(null);
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load planogram.'));
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
          setLoadedId(id);
        }
      });
    return () => controller.abort();
  }, [id]);

  if (!id) return <p role="alert">Planogram ID is missing.</p>;

  if (loading || loadedId !== id) {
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
          <p role="alert" className="text-lt-muted">{error || 'Planogram not found'}</p>
          <Link to="/planograms" className="text-[#e8702a] mt-4 inline-block font-medium">
            Back to Planograms
          </Link>
        </div>
      </div>
    );
  }

  const handleAnalyze = () => {
    navigate(`/analyze?planogramId=${encodeURIComponent(planogram.planogramId)}`);
  };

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

            <SectionLabel className="mb-4">Planogram #{planogram.planogramId}</SectionLabel>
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
              <span className="text-lt-text font-medium">{[...new Set(planogram.products.map(p => p.categoryName).filter(Boolean))].join(', ') || 'Not provided'}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Rows
              </span>
              <span className="text-lt-text font-medium">{planogram.layout?.rows ?? '—'}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Columns
              </span>
              <span className="text-lt-text font-medium">{planogram.layout?.columns ?? '—'}</span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                Products
              </span>
              <span className="text-lt-text font-medium">{planogram.products.length}</span>
            </div>
          </div>

          {/* Expected Shelf Layout */}
          <div className="lt-card p-6 mb-8">
            <SectionLabel className="mb-6">Expected Shelf Layout</SectionLabel>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm text-lt-muted">
                <thead><tr>{['Product', 'SKU', 'Quantity', 'Row', 'Order', 'Position'].map(label => <th key={label} className="p-3">{label}</th>)}</tr></thead>
                <tbody>{planogram.products.map(product => (
                  <tr key={product.planogramProductId} className="border-t border-lt-border">
                    <td className="p-3">
                      {product.referenceImageUrl && <MediaImage src={product.referenceImageUrl} alt="" className="w-10 h-10 object-contain inline-block mr-2" />}
                      {product.productName || product.productId}
                    </td>
                    <td className="p-3">{product.skuCode ?? '—'}</td>
                    <td className="p-3">{product.expectedQuantity ?? '—'}</td>
                    <td className="p-3">{product.expectedRow ?? '—'}</td>
                    <td className="p-3">{product.expectedOrder ?? '—'}</td>
                    <td className="p-3">{product.expectedPosition ?? '—'}</td>
                  </tr>
                ))}</tbody>
              </table>
              {planogram.products.length === 0 && <p className="text-lt-muted py-4">No product expectations provided.</p>}
            </div>
            <p className="mt-4 text-sm text-lt-muted">Store: {planogram.storeId} · Zone: {planogram.zoneName || '—'} ({planogram.zoneCode || '—'})</p>
            <p className="mt-2 text-sm text-lt-muted">Valid: {planogram.validFrom || '—'} to {planogram.validTo || '—'} · Status: {planogram.status}</p>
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
