import React, { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { RefreshCw } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { operationalRoles } from '../api/auth';
import { fetchDashboardOverview, type DashboardOverviewResponse } from '../api/dashboard';
import { apiErrorMessage } from '../api/errors';
import { fetchStores, type StoreResponse } from '../api/stores';
import { useAuth } from '../auth/authContext';

const statusStyles: Record<string, string> = {
  PENDING: 'border-amber-200 bg-amber-50 text-amber-700',
  PROCESSING: 'border-blue-200 bg-blue-50 text-blue-700',
  COMPLETED: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  FAILED: 'border-red-200 bg-red-50 text-red-700',
};

const localDate = (date: Date) => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

const defaultDateRange = () => {
  const to = new Date();
  const from = new Date(to);
  from.setDate(from.getDate() - 29);
  return { from: localDate(from), to: localDate(to) };
};

const dateInstant = (date: string, endOfDay: boolean) =>
  new Date(`${date}T${endOfDay ? '23:59:59.999' : '00:00:00'}`).toISOString();

const formatDateTime = (value: string | null) => value
  ? new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
  : 'Time unavailable';

const formatChartDate = (value: string) => new Intl.DateTimeFormat(undefined, {
  month: 'short', day: 'numeric',
}).format(new Date(`${value}T12:00:00`));

const InspectionTrendChart = ({ data }: { data: DashboardOverviewResponse['inspectionTrend'] }) => {
  if (data.length === 0) return <p className="py-16 text-center text-sm text-lt-muted">No inspections in this range.</p>;
  const maximum = Math.max(...data.map((point) => point.inspectionCount), 1);
  return <div className="overflow-x-auto pb-2">
    <div className="flex h-52 min-w-[560px] items-end gap-2" aria-label="Daily inspection count chart">
      {data.map((point) => <div key={point.date} className="flex min-w-5 flex-1 flex-col items-center justify-end gap-2">
        <span className="text-[10px] font-medium tabular-nums text-lt-muted">{point.inspectionCount}</span>
        <div className="w-full max-w-8 rounded-t-md bg-[#e8702a]" style={{ height: `${Math.max(4, (point.inspectionCount / maximum) * 132)}px` }} />
        <span className="whitespace-nowrap text-[9px] text-lt-dim">{formatChartDate(point.date)}</span>
      </div>)}
    </div>
  </div>;
};

const ComplianceTrendChart = ({ data }: { data: DashboardOverviewResponse['complianceTrend'] }) => {
  const points = data.filter((point) => point.averageBlockComplianceScore !== null && point.eligibleSessionCount > 0);
  if (points.length === 0) return <p className="py-16 text-center text-sm text-lt-muted">No eligible block-compliance-v2 scores in this range.</p>;
  const width = 600;
  const height = 170;
  const coordinates = points.map((point, index) => ({
    ...point,
    x: points.length === 1 ? width / 2 : 24 + (index / (points.length - 1)) * (width - 48),
    y: 16 + ((100 - (point.averageBlockComplianceScore ?? 0)) / 100) * (height - 44),
  }));
  return <div className="overflow-x-auto">
    <svg viewBox={`0 0 ${width} ${height}`} className="h-52 min-w-[560px] w-full" role="img" aria-label="Average block compliance percentage trend">
      {[0, 25, 50, 75, 100].map((score) => {
        const y = 16 + ((100 - score) / 100) * (height - 44);
        return <g key={score}><line x1="24" y1={y} x2={width - 24} y2={y} stroke="#e5e7eb" strokeWidth="1" />
          <text x="26" y={y - 4} fontSize="9" fill="#7c7c7c">{score}%</text></g>;
      })}
      {coordinates.length > 1 && <polyline fill="none" stroke="#3D8B41" strokeWidth="3" strokeLinejoin="round"
        points={coordinates.map((point) => `${point.x},${point.y}`).join(' ')} />}
      {coordinates.map((point) => <g key={point.date}>
        <circle cx={point.x} cy={point.y} r="4" fill="#3D8B41"><title>{formatChartDate(point.date)}: {point.averageBlockComplianceScore?.toFixed(1)}%</title></circle>
        <text x={point.x} y={height - 6} textAnchor="middle" fontSize="9" fill="#7c7c7c">{formatChartDate(point.date)}</text>
      </g>)}
    </svg>
  </div>;
};

const Overview: React.FC = () => {
  const { user } = useAuth();
  const canOperate = Boolean(user && operationalRoles.includes(user.role));
  const defaults = useMemo(() => defaultDateRange(), []);
  const [searchParams, setSearchParams] = useSearchParams();
  const queryKey = searchParams.toString();
  const [filters, setFilters] = useState({
    storeId: searchParams.get('storeId') || '',
    from: searchParams.get('from') || defaults.from,
    to: searchParams.get('to') || defaults.to,
  });
  const [dashboard, setDashboard] = useState<DashboardOverviewResponse | null>(null);
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [loading, setLoading] = useState(canOperate);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!canOperate) return;
    const controller = new AbortController();
    fetchStores(controller.signal).then(setStores).catch(() => undefined);
    return () => controller.abort();
  }, [canOperate]);

  useEffect(() => {
    if (!canOperate) return;
    const controller = new AbortController();
    const params = new URLSearchParams(queryKey);
    const from = params.get('from') || defaults.from;
    const to = params.get('to') || defaults.to;
    queueMicrotask(() => { if (!controller.signal.aborted) { setLoading(true); setError(null); } });
    fetchDashboardOverview({
      createdFrom: dateInstant(from, false),
      createdTo: dateInstant(to, true),
      storeId: params.get('storeId') || undefined,
      timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
    }, controller.signal)
      .then(setDashboard)
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) setError(apiErrorMessage(requestError, 'Dashboard data could not be loaded.'));
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [canOperate, defaults.from, defaults.to, queryKey, reloadKey]);

  const applyFilters = (event: React.FormEvent) => {
    event.preventDefault();
    const next = new URLSearchParams();
    if (filters.storeId) next.set('storeId', filters.storeId);
    next.set('from', filters.from);
    next.set('to', filters.to);
    setSearchParams(next);
  };

  const metrics = dashboard ? [
    { label: 'Total inspections', value: String(dashboard.totalInspections) },
    { label: 'Completed', value: String(dashboard.completedInspections) },
    { label: 'Pending', value: String(dashboard.pendingInspections) },
    { label: 'Processing', value: String(dashboard.processingInspections) },
    { label: 'Failed', value: String(dashboard.failedInspections) },
    { label: 'Avg. block compliance', value: dashboard.averageBlockComplianceScore === null
      ? 'No data' : `${dashboard.averageBlockComplianceScore.toFixed(1)}%`, accent: true },
  ] : [];

  return <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
    <Navbar />
    <main className="px-5 pb-20 pt-24"><div className="mx-auto max-w-6xl">
      <div className="mb-9 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div><SectionLabel className="mb-4">Operational analytics</SectionLabel>
          <h1 className="font-space text-3xl font-semibold text-lt-text sm:text-5xl" style={{ letterSpacing: '-0.04em' }}>See what is happening across your stores.</h1>
          <p className="mt-3 text-sm text-lt-muted">Inspection metrics use persisted MongoDB sessions and immutable snapshots.</p>
        </div>
        {canOperate && <button type="button" onClick={() => setReloadKey((value) => value + 1)} disabled={loading}
          className="inline-flex items-center justify-center gap-2 rounded-full border border-lt-border bg-lt-surface px-4 py-2 text-sm font-medium text-lt-text disabled:opacity-50">
          <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
        </button>}
      </div>

      {!canOperate && <div className="lt-card p-8 text-sm text-lt-muted">Dashboard analytics are available to operational roles with authorized Store access.</div>}

      {canOperate && <>
        <form onSubmit={applyFilters} className="lt-card mb-7 grid gap-4 p-5 sm:grid-cols-4">
          <label className="text-xs font-medium text-lt-muted">Store
            <select value={filters.storeId} onChange={(event) => setFilters((current) => ({ ...current, storeId: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text">
              <option value="">All accessible stores</option>
              {stores.map((store) => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeCode || store.storeId}</option>)}
            </select>
          </label>
          <label className="text-xs font-medium text-lt-muted">From
            <input type="date" required value={filters.from} max={filters.to} onChange={(event) => setFilters((current) => ({ ...current, from: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text" />
          </label>
          <label className="text-xs font-medium text-lt-muted">To
            <input type="date" required value={filters.to} min={filters.from} onChange={(event) => setFilters((current) => ({ ...current, to: event.target.value }))}
              className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text" />
          </label>
          <div className="flex items-end"><button type="submit" disabled={loading}
            className="w-full rounded-full bg-[#e8702a] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#d2611f] disabled:opacity-50">Apply filters</button></div>
        </form>

        {loading && <div className="lt-card p-14 text-center text-lt-muted" role="status">Loading dashboard analytics...</div>}
        {!loading && error && <div className="lt-card border-red-200 p-8 text-center" role="alert"><p className="text-red-700">{error}</p>
          <button type="button" onClick={() => setReloadKey((value) => value + 1)} className="mt-4 text-sm font-medium text-[#e8702a]">Try again</button></div>}

        {!loading && !error && dashboard && <>
          <div className="mb-4 grid grid-cols-2 gap-4 lg:grid-cols-3 xl:grid-cols-6">
            {metrics.map((metric) => <div key={metric.label} className="lt-card p-5">
              <span className="mb-3 block text-[10px] font-medium uppercase tracking-[0.18em] text-lt-dim">{metric.label}</span>
              <span className={`text-2xl font-semibold tabular-nums ${metric.accent ? 'text-[#3D8B41]' : 'text-lt-text'}`}>{metric.value}</span>
            </div>)}
          </div>
          <p className="mb-9 text-xs text-lt-dim">Average Block Compliance uses {dashboard.eligibleBlockComplianceSessions} completed block-compliance-v2 session{dashboard.eligibleBlockComplianceSessions === 1 ? '' : 's'} with an available raw score. Sessions without a valid score are excluded.</p>

          <div className="mb-10 grid gap-5 lg:grid-cols-2">
            <section className="lt-card p-6"><SectionLabel className="mb-5">Inspections by creation day</SectionLabel><InspectionTrendChart data={dashboard.inspectionTrend} /></section>
            <section className="lt-card p-6"><SectionLabel className="mb-5">Block Compliance trend (%)</SectionLabel><ComplianceTrendChart data={dashboard.complianceTrend} /></section>
          </div>

          <div className="grid gap-7 lg:grid-cols-[2fr_1fr]">
            <section><div className="mb-5 flex items-center justify-between"><SectionLabel>Recent inspections</SectionLabel>
              <Link to="/history" className="text-sm font-medium text-lt-muted hover:text-lt-text">View all →</Link></div>
              {dashboard.recentInspections.length === 0 ? <div className="lt-card p-10 text-center text-sm text-lt-muted">No inspections match these filters.</div>
                : <div className="space-y-3">{dashboard.recentInspections.map((inspection) => <Link key={inspection.sessionId} to={`/results/${encodeURIComponent(inspection.sessionId)}`} className="lt-card lt-card-link block p-5">
                  <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between"><div>
                    <div className="mb-2 flex flex-wrap items-center gap-2"><h3 className="font-medium text-lt-text">{inspection.planogramName || inspection.planogramId || 'Planogram unavailable'}</h3>
                      <span className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold ${statusStyles[inspection.status] || 'border-lt-border text-lt-muted'}`}>{inspection.status}</span></div>
                    <p className="text-sm text-lt-muted">{inspection.storeName || inspection.storeId || 'Store unavailable'} · {formatDateTime(inspection.createdAt)}</p>
                  </div><div className="sm:text-right"><p className="text-xl font-semibold tabular-nums text-[#3D8B41]">{inspection.blockComplianceScore === null ? 'Unavailable' : `${inspection.blockComplianceScore.toFixed(1)}%`}</p>
                    <p className="mt-1 text-xs text-lt-dim">Block Compliance</p></div></div>
                </Link>)}</div>}
            </section>

            <section><SectionLabel className="mb-5">Recently inspected stores</SectionLabel>
              <div className="lt-card divide-y divide-lt-border">{dashboard.recentStores.length === 0
                ? <p className="p-8 text-center text-sm text-lt-muted">No store activity in this range.</p>
                : dashboard.recentStores.map((store) => <div key={store.storeId} className="p-5"><p className="font-medium text-lt-text">{store.storeName || store.storeId}</p>
                  <p className="mt-1 text-sm text-lt-muted">{store.inspectionCount} inspection{store.inspectionCount === 1 ? '' : 's'}</p><p className="mt-1 text-xs text-lt-dim">Last: {formatDateTime(store.lastInspectionAt)}</p></div>)}</div>
            </section>
          </div>

          <div className="mt-12 grid gap-4 sm:grid-cols-2"><Link to="/analyze" className="lt-card lt-card-link block p-6"><SectionLabel className="mb-3">Quick action</SectionLabel><h3 className="text-lg font-medium text-lt-text">Analyze a Shelf</h3><p className="mt-2 text-sm text-lt-muted">Upload a shelf image and start an inspection.</p></Link>
            <Link to="/planograms" className="lt-card lt-card-link block p-6"><SectionLabel className="mb-3">Manage</SectionLabel><h3 className="text-lg font-medium text-lt-text">Explore Planograms</h3><p className="mt-2 text-sm text-lt-muted">Review active and draft shelf layouts.</p></Link></div>
        </>}
      </>}
    </div></main>
  </div>;
};

export default Overview;
