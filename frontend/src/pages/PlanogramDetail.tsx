import React, { useEffect, useState } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { fetchPlanogram, updatePlanogramStatus } from '../api/planograms';
import type { PlanogramResponse, PlanogramStatus } from '../api/planograms';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';
import { planogramEditorRoles } from '../api/auth';

const lifecycleTransitions: Record<PlanogramStatus, PlanogramStatus[]> = {
  DRAFT: ['ACTIVE', 'INACTIVE'], ACTIVE: ['INACTIVE', 'EXPIRED'], INACTIVE: ['DRAFT', 'ACTIVE'], EXPIRED: ['DRAFT'],
};

const PlanogramDetail: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';

  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [loadedId, setLoadedId] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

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

  const changeStatus = async (target: PlanogramStatus) => {
    if (!planogram || actionBusy || !window.confirm(`Change ${planogram.code} from ${planogram.status} to ${target}?`)) return;
    setActionBusy(true); setActionError(null);
    try { setPlanogram(await updatePlanogramStatus(planogram.planogramId, target)); }
    catch (err) { setActionError(apiErrorMessage(err, 'Failed to change Planogram status.')); }
    finally { setActionBusy(false); }
  };

  const rowCount = Math.max(1, planogram.layout?.rows ?? 0,
    ...planogram.products.map(product => product.expectedRow ?? 0));
  const shelves = Array.from({ length: rowCount }, (_, index) => planogram.products
    .filter(product => (product.expectedRow ?? 1) === index + 1)
    .sort((left, right) => (left.expectedOrder ?? 0) - (right.expectedOrder ?? 0)));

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
              <span className="text-[10px] tracking-wider uppercase font-semibold text-[#3D8B41] bg-[#3D8B41]/10 px-2.5 py-1 rounded-full">{planogram.status}</span>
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

            <div className="space-y-4 mb-8">
              {shelves.map((blocks, rowIndex) => (
                <div key={rowIndex} className="rounded-xl border-2 border-[#0F1115]/15 bg-lt-elevated p-3">
                  <p className="text-[10px] uppercase tracking-[0.18em] text-lt-dim mb-2">Shelf {rowIndex + 1}</p>
                  <div className="flex gap-2 min-h-24 overflow-x-auto">
                    {blocks.length === 0 ? <div className="flex-1 grid place-items-center text-xs text-lt-dim border border-dashed border-lt-border rounded-lg">Empty</div> : blocks.map((block, blockIndex) => (
                      <div key={block.planogramProductId} className="min-w-32 flex-1 max-w-52 rounded-lg bg-white border border-lt-border p-3 text-center">
                        {(block.thumbnailUrl || block.referenceImageUrl) && <MediaImage src={block.thumbnailUrl || block.referenceImageUrl!} alt="" className="w-full h-16 object-contain mb-2" />}
                        <p className="text-[10px] text-lt-dim">Block {blockIndex + 1}</p>
                        <p className="font-medium text-sm text-lt-text truncate">{block.productName || block.productId}</p>
                        <p className="text-[10px] font-mono text-lt-muted truncate">{block.skuCode || block.productId}</p>
                        <p className="mt-1 text-[10px] text-[#e8702a]">Qty {block.expectedQuantity ?? 1}</p>
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>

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
          {actionError && <p role="alert" className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">{actionError}</p>}
          <div className="flex gap-4">
            {user && planogramEditorRoles.includes(user.role) && ['DRAFT', 'INACTIVE'].includes(planogram.status) && <Link
              to={`/planograms/${encodeURIComponent(planogram.planogramId)}/edit`}
              className="bg-[#0F1115] hover:bg-black text-white text-sm font-medium px-6 py-3 rounded-full transition-colors flex items-center"
            >
              Edit Planogram
            </Link>}
            {planogram.status === 'ACTIVE' && <button
              onClick={handleAnalyze}
              className="bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/25 focus:outline-none"
            >
              Analyze Shelf
            </button>}
            <Link
              to="/history"
              className="lt-card bg-lt-surface text-lt-muted hover:text-lt-text text-sm font-medium px-6 py-3 rounded-full transition-colors flex items-center"
            >
              View History
            </Link>
            {isAdmin && lifecycleTargets(planogram.status as PlanogramStatus).map(target => <button key={target} disabled={actionBusy} onClick={() => void changeStatus(target)} className="rounded-full border border-lt-border px-4 py-2 text-sm text-[#e8702a] disabled:opacity-40">Set {target}</button>)}
          </div>
        </div>
      </div>
    </div>
  );
};

const lifecycleTargets = (status: PlanogramStatus): PlanogramStatus[] => lifecycleTransitions[status] ?? [];

export default PlanogramDetail;
