import React, { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ChevronLeft, ChevronRight, RefreshCw } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { apiErrorMessage } from '../api/errors';
import { fetchInspectionHistory, type InspectionHistoryPage, type InspectionStatus } from '../api/inspections';
import { fetchPlanograms, type PlanogramResponse } from '../api/planograms';
import { fetchStores, type StoreResponse } from '../api/stores';

const PAGE_SIZE = 10;
const statuses: InspectionStatus[] = ['PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'];
const statusStyle: Record<InspectionStatus, string> = {
  PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  PROCESSING: 'bg-blue-50 text-blue-700 border-blue-200',
  COMPLETED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  FAILED: 'bg-red-50 text-red-700 border-red-200',
};

const dateInstant = (date: string, endOfDay: boolean) => {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return undefined;
  const value = new Date(`${date}T${endOfDay ? '23:59:59.999' : '00:00:00'}`);
  return Number.isNaN(value.getTime()) ? undefined : value.toISOString();
};
const startInstant = (date: string) => dateInstant(date, false);
const endInstant = (date: string) => dateInstant(date, true);
const formatDate = (value: string | null) => value
  ? new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
  : 'Time unavailable';

const History: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryKey = searchParams.toString();
  const page = Math.max(0, Number.parseInt(searchParams.get('page') || '0', 10) || 0);
  const [filters, setFilters] = useState({
    storeId: searchParams.get('storeId') || '',
    planogramId: searchParams.get('planogramId') || '',
    status: searchParams.get('status') || '',
    from: searchParams.get('from') || '',
    to: searchParams.get('to') || '',
  });
  const [history, setHistory] = useState<InspectionHistoryPage | null>(null);
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [planograms, setPlanograms] = useState<PlanogramResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.allSettled([fetchStores(controller.signal), fetchPlanograms(controller.signal)]).then(([storeResult, planogramResult]) => {
      if (storeResult.status === 'fulfilled') setStores(storeResult.value);
      if (planogramResult.status === 'fulfilled') setPlanograms(planogramResult.value);
    });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    const params = new URLSearchParams(queryKey);
    queueMicrotask(() => {
      if (!controller.signal.aborted) {
        setLoading(true);
        setError(null);
      }
    });
    fetchInspectionHistory({
      page,
      size: PAGE_SIZE,
      storeId: params.get('storeId') || undefined,
      planogramId: params.get('planogramId') || undefined,
      status: (params.get('status') || undefined) as InspectionStatus | undefined,
      createdFrom: startInstant(params.get('from') || ''),
      createdTo: endInstant(params.get('to') || ''),
    }, controller.signal)
      .then(setHistory)
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) setError(apiErrorMessage(requestError, 'Inspection history could not be loaded.'));
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [page, queryKey, reloadKey]);

  const visiblePlanograms = useMemo(() => filters.storeId
    ? planograms.filter((planogram) => planogram.storeId === filters.storeId)
    : planograms, [filters.storeId, planograms]);

  const applyFilters = (event: React.FormEvent) => {
    event.preventDefault();
    setLoading(true);
    const next = new URLSearchParams();
    if (filters.storeId) next.set('storeId', filters.storeId);
    if (filters.planogramId) next.set('planogramId', filters.planogramId);
    if (filters.status) next.set('status', filters.status);
    if (filters.from) next.set('from', filters.from);
    if (filters.to) next.set('to', filters.to);
    next.set('page', '0');
    setSearchParams(next);
  };

  const changePage = (nextPage: number) => {
    setLoading(true);
    const next = new URLSearchParams(searchParams);
    next.set('page', String(nextPage));
    setSearchParams(next);
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5"><div className="max-w-6xl mx-auto">
        <div className="mb-9 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div><SectionLabel className="mb-4">Inspection History</SectionLabel>
            <h1 className="font-space text-3xl sm:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>Review historical inspections.</h1>
            <p className="mt-3 text-sm text-lt-muted">Metadata and scores are read from immutable MongoDB inspection snapshots.</p>
          </div>
          <button type="button" onClick={() => setReloadKey((value) => value + 1)} disabled={loading}
            className="inline-flex items-center justify-center gap-2 rounded-full border border-lt-border bg-lt-surface px-4 py-2 text-sm font-medium text-lt-text disabled:opacity-50">
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>

        <form onSubmit={applyFilters} className="lt-card mb-7 grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-5">
          <label className="text-xs font-medium text-lt-muted">Store
            <select value={filters.storeId} onChange={(event) => setFilters((current) => ({ ...current, storeId: event.target.value, planogramId: '' }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text">
              <option value="">All accessible stores</option>
              {stores.map((store) => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeCode || store.storeId}</option>)}
            </select>
          </label>
          <label className="text-xs font-medium text-lt-muted">Planogram
            <select value={filters.planogramId} onChange={(event) => setFilters((current) => ({ ...current, planogramId: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text">
              <option value="">All planograms</option>
              {visiblePlanograms.map((planogram) => <option key={planogram.planogramId} value={planogram.planogramId}>{planogram.name || planogram.code}</option>)}
            </select>
          </label>
          <label className="text-xs font-medium text-lt-muted">Status
            <select value={filters.status} onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text">
              <option value="">All statuses</option>{statuses.map((status) => <option key={status} value={status}>{status}</option>)}
            </select>
          </label>
          <label className="text-xs font-medium text-lt-muted">From
            <input type="date" value={filters.from} max={filters.to || undefined} onChange={(event) => setFilters((current) => ({ ...current, from: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text" />
          </label>
          <label className="text-xs font-medium text-lt-muted">To
            <input type="date" value={filters.to} min={filters.from || undefined} onChange={(event) => setFilters((current) => ({ ...current, to: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text" />
          </label>
          <div className="flex gap-2 sm:col-span-2 lg:col-span-5">
            <button type="submit" className="rounded-full bg-[#e8702a] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#d2611f]">Apply filters</button>
            <button type="button" onClick={() => { setFilters({ storeId: '', planogramId: '', status: '', from: '', to: '' }); setSearchParams({ page: '0' }); }}
              className="rounded-full border border-lt-border px-5 py-2.5 text-sm font-medium text-lt-muted hover:text-lt-text">Clear</button>
          </div>
        </form>

        {loading && <div className="lt-card p-12 text-center text-lt-muted" role="status">Loading inspection history...</div>}
        {!loading && error && <div className="lt-card border-red-200 p-8 text-center" role="alert"><p className="text-red-700">{error}</p><button type="button" onClick={() => setReloadKey((value) => value + 1)} className="mt-4 text-sm font-medium text-[#e8702a]">Try again</button></div>}
        {!loading && !error && history?.content.length === 0 && <div className="lt-card p-12 text-center"><p className="font-medium text-lt-text">No inspections found.</p><p className="mt-2 text-sm text-lt-muted">Adjust the filters or run a new inspection.</p></div>}
        {!loading && !error && history && history.content.length > 0 && <>
          <div className="space-y-3">{history.content.map((inspection) => {
            const zone = inspection.zoneName || inspection.zoneCode;
            return <Link key={inspection.sessionId} to={`/results/${encodeURIComponent(inspection.sessionId)}`} className="lt-card lt-card-link block p-5 sm:p-6">
              <div className="flex flex-col gap-5 sm:flex-row sm:items-start sm:justify-between">
                <div className="min-w-0 flex-1"><div className="mb-2 flex flex-wrap items-center gap-2">
                  <h2 className="truncate text-lg font-medium text-lt-text">{inspection.planogramName || inspection.planogramId || 'Planogram metadata unavailable'}</h2>
                  <span className={`rounded-full border px-2.5 py-1 text-[11px] font-semibold ${statusStyle[inspection.status]}`}>{inspection.status}</span>
                </div>
                <p className="text-sm text-lt-muted">{inspection.storeName || inspection.storeId || 'Store metadata unavailable'}{zone ? ` · ${zone}` : ''}</p>
                <p className="mt-2 text-xs text-lt-dim">Created {formatDate(inspection.createdAt)} · Session {inspection.sessionId}</p>
                {inspection.status === 'FAILED' && inspection.failureReason && <p className="mt-3 text-sm text-red-700">{inspection.failureReason}</p>}</div>
                <div className="flex shrink-0 gap-6 sm:text-right"><div><p className="text-2xl font-semibold tabular-nums text-lt-text">{inspection.blockComplianceScore == null ? '—' : `${Math.round(inspection.blockComplianceScore)}%`}</p><p className="mt-1 text-xs text-lt-dim">Block compliance</p></div>
                  {inspection.quantityScore != null && <div><p className="text-2xl font-semibold tabular-nums text-lt-text">{Math.round(inspection.quantityScore)}%</p><p className="mt-1 text-xs text-lt-dim">Quantity KPI</p></div>}</div>
              </div>
            </Link>;
          })}</div>
          <div className="mt-7 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-sm text-lt-muted">{history.totalElements} inspection{history.totalElements === 1 ? '' : 's'} · Page {history.page + 1} of {Math.max(history.totalPages, 1)}</p>
            <div className="flex gap-2"><button type="button" disabled={history.first} onClick={() => changePage(history.page - 1)} className="inline-flex items-center gap-1 rounded-full border border-lt-border bg-lt-surface px-4 py-2 text-sm text-lt-text disabled:opacity-40"><ChevronLeft className="h-4 w-4" /> Previous</button>
              <button type="button" disabled={history.last} onClick={() => changePage(history.page + 1)} className="inline-flex items-center gap-1 rounded-full border border-lt-border bg-lt-surface px-4 py-2 text-sm text-lt-text disabled:opacity-40">Next <ChevronRight className="h-4 w-4" /></button></div>
          </div>
        </>}
      </div></main>
    </div>
  );
};

export default History;
