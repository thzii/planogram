import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { duplicatePlanogram, fetchPlanograms, updatePlanogramStatus } from '../api/planograms';
import type { PlanogramResponse, PlanogramStatus } from '../api/planograms';
import { fetchStores } from '../api/stores';
import type { StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';
import { planogramEditorRoles } from '../api/auth';

const inputClass = 'rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-sm text-lt-text focus:outline-none focus:border-[#e8702a]/40';
const transitions: Record<PlanogramStatus, PlanogramStatus[]> = {
  DRAFT: ['ACTIVE', 'INACTIVE'], ACTIVE: ['INACTIVE', 'EXPIRED'], INACTIVE: ['DRAFT', 'ACTIVE'], EXPIRED: ['DRAFT'],
};

export default function Planograms() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [planograms, setPlanograms] = useState<PlanogramResponse[]>([]);
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [filters, setFilters] = useState<{ storeId: string; status: '' | PlanogramStatus; search: string }>({ storeId: '', status: '', search: '' });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [duplicate, setDuplicate] = useState<PlanogramResponse | null>(null);
  const [duplicateCode, setDuplicateCode] = useState('');
  const [duplicateName, setDuplicateName] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchPlanograms(controller.signal, { storeId: filters.storeId || undefined, status: filters.status || undefined, search: filters.search }),
      fetchStores(controller.signal),
    ]).then(([items, storeItems]) => {
      if (!controller.signal.aborted) { setPlanograms(items); setStores(storeItems); }
    }).catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load planograms.')); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [filters]);

  const changeFilters = (patch: Partial<typeof filters>) => {
    setLoading(true); setError(null); setFilters(current => ({ ...current, ...patch }));
  };

  const changeStatus = async (planogram: PlanogramResponse, status: PlanogramStatus) => {
    if (!window.confirm(`Change ${planogram.code} from ${planogram.status} to ${status}?`)) return;
    setBusyId(planogram.planogramId); setError(null); setSuccess(null);
    try {
      const updated = await updatePlanogramStatus(planogram.planogramId, status);
      setPlanograms(current => current.map(item => item.planogramId === updated.planogramId ? updated : item)
        .filter(item => !filters.status || item.status === filters.status));
      setSuccess(`${planogram.code} is now ${status}.`);
    } catch (err) { setError(apiErrorMessage(err, 'Failed to change Planogram status.')); }
    finally { setBusyId(null); }
  };

  const openDuplicate = (planogram: PlanogramResponse) => {
    setDuplicate(planogram); setDuplicateCode(`${planogram.code}-COPY`); setDuplicateName(`${planogram.name} Copy`);
    setError(null); setSuccess(null);
  };

  const submitDuplicate = async () => {
    if (!duplicate || busyId) return;
    if (!duplicateCode.trim() || !duplicateName.trim()) return setError('New Code and Name are required.');
    setBusyId(duplicate.planogramId); setError(null);
    try {
      const created = await duplicatePlanogram(duplicate.planogramId, duplicateCode.trim(), duplicateName.trim());
      setDuplicate(null); navigate(`/planograms/${encodeURIComponent(created.planogramId)}/edit`);
    } catch (err) { setError(apiErrorMessage(err, 'Failed to duplicate Planogram.')); }
    finally { setBusyId(null); }
  };

  return <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
    <Navbar />
    <main className="pt-24 pb-20 px-5 max-w-6xl mx-auto">
      <div className="mb-8"><SectionLabel className="mb-4">Planograms</SectionLabel><h1 className="font-space text-3xl sm:text-5xl font-semibold text-lt-text">Manage shelf layout lifecycle.</h1>{user && planogramEditorRoles.includes(user.role) && <Link to="/planograms/create" className="inline-block mt-6 bg-[#e8702a] text-white font-medium px-6 py-3 rounded-full">Create Planogram</Link>}</div>
      <section className="lt-card p-4 mb-6 grid gap-3 md:grid-cols-3">
        <input aria-label="Search Planograms" className={inputClass} placeholder="Search Code or Name" value={filters.search} onChange={event => changeFilters({ search: event.target.value })} />
        <select aria-label="Filter by Store" className={inputClass} value={filters.storeId} onChange={event => changeFilters({ storeId: event.target.value })}><option value="">All Stores</option>{stores.map(store => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeCode || store.storeId}</option>)}</select>
        <select aria-label="Filter by status" className={inputClass} value={filters.status} onChange={event => changeFilters({ status: event.target.value as '' | PlanogramStatus })}><option value="">All statuses</option>{(['DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED'] as const).map(status => <option key={status}>{status}</option>)}</select>
      </section>
      {error && <p role="alert" className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">{error}</p>}
      {success && <p role="status" className="mb-5 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700">{success}</p>}
      {loading ? <p role="status" className="text-center text-lt-muted mt-20">Loading planograms...</p> : planograms.length === 0 ? <div className="lt-card p-10 text-center text-lt-muted">No Planograms match these filters.</div> : <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">{planograms.map(planogram => {
        const status = planogram.status as PlanogramStatus;
        const editable = Boolean(user && planogramEditorRoles.includes(user.role) && (status === 'DRAFT' || status === 'INACTIVE'));
        return <article key={planogram.planogramId} className="lt-card p-6"><div className="flex items-start justify-between gap-3 mb-4"><span className="font-mono text-xs text-lt-dim">{planogram.code}</span><span className="rounded-full bg-lt-elevated px-2 py-1 text-[9px] font-semibold">{status}</span></div><Link to={`/planograms/${encodeURIComponent(planogram.planogramId)}`} className="text-xl font-medium text-lt-text hover:text-[#e8702a]">{planogram.name}</Link><p className="mt-2 text-sm text-lt-muted">{planogram.zoneName || 'Zone not provided'}</p><div className="mt-5 space-y-2 border-t border-lt-border pt-4 text-sm"><p>Store: <span className="font-medium">{stores.find(store => store.storeId === planogram.storeId)?.storeName || planogram.storeId}</span></p><p>Layout: <span className="font-medium">{planogram.layout?.rows ?? '—'} × {planogram.layout?.columns ?? '—'}</span></p><p>Blocks: <span className="font-medium">{planogram.products.length}</span></p></div><div className="mt-5 flex flex-wrap gap-2"><Link to={`/planograms/${encodeURIComponent(planogram.planogramId)}`} className="rounded-full border border-lt-border px-3 py-2 text-xs">View</Link>{editable && <Link to={`/planograms/${encodeURIComponent(planogram.planogramId)}/edit`} className="rounded-full border border-lt-border px-3 py-2 text-xs">Edit</Link>}{status === 'ACTIVE' && <button onClick={() => navigate(`/analyze?planogramId=${encodeURIComponent(planogram.planogramId)}`)} className="rounded-full bg-[#e8702a] px-3 py-2 text-xs text-white">Analyze</button>}{isAdmin && <button onClick={() => openDuplicate(planogram)} className="rounded-full border border-lt-border px-3 py-2 text-xs">Duplicate</button>}</div>{isAdmin && <div className="mt-3 flex flex-wrap gap-2">{transitions[status].map(target => <button key={target} disabled={busyId === planogram.planogramId} onClick={() => void changeStatus(planogram, target)} className="text-xs text-[#e8702a] disabled:opacity-40">Set {target}</button>)}</div>}</article>;
      })}</div>}
      {duplicate && <div className="fixed inset-0 z-50 grid place-items-center bg-black/40 px-5" role="dialog" aria-modal="true" aria-label="Duplicate Planogram"><div className="lt-card w-full max-w-lg p-6"><h2 className="text-xl font-semibold text-lt-text">Duplicate {duplicate.code}</h2><p className="mt-2 text-sm text-lt-muted">Layout and SKU blocks are copied into a new DRAFT. Inspection history is not copied.</p>{duplicate.products.some(product => product.isActive === false) && <p role="alert" className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">The source contains inactive Products. They remain visible in the copy, but the copy cannot be activated until every referenced Product is active.</p>}<div className="mt-5 space-y-4"><label className="block text-sm text-lt-muted">New Code<input maxLength={100} className={`${inputClass} mt-1 w-full`} value={duplicateCode} onChange={event => setDuplicateCode(event.target.value)} /></label><label className="block text-sm text-lt-muted">New Name<input maxLength={255} className={`${inputClass} mt-1 w-full`} value={duplicateName} onChange={event => setDuplicateName(event.target.value)} /></label></div><div className="mt-6 flex justify-end gap-3"><button disabled={Boolean(busyId)} onClick={() => setDuplicate(null)} className="rounded-full border border-lt-border px-4 py-2 text-sm">Cancel</button><button disabled={Boolean(busyId)} onClick={() => void submitDuplicate()} className="rounded-full bg-[#e8702a] px-4 py-2 text-sm text-white disabled:opacity-40">{busyId ? 'Duplicating...' : 'Duplicate'}</button></div></div></div>}
    </main>
  </div>;
}
