import React, { useEffect, useMemo, useState } from 'react';
import axios from 'axios';
import { Building2, MapPin, Pencil, Plus, RefreshCw, Save, X } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { createStore, fetchStore, fetchStores, updateStore } from '../api/stores';
import type { StoreRequest, StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';

type StatusFilter = 'ALL' | 'ACTIVE' | 'INACTIVE';

interface StoreFormState {
  storeCode: string;
  storeName: string;
  address: string;
  region: string;
  gpsLat: string;
  gpsLong: string;
  ownerName: string;
  ownerPhone: string;
  isActive: boolean;
}

const emptyForm: StoreFormState = {
  storeCode: '', storeName: '', address: '', region: '', gpsLat: '', gpsLong: '',
  ownerName: '', ownerPhone: '', isActive: true,
};

const Stores: React.FC = () => {
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [selected, setSelected] = useState<StoreResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [detailError, setDetailError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [form, setForm] = useState<StoreFormState | null>(null);
  const [editingId, setEditingId] = useState<string | null>(null);

  const loadStores = async (signal?: AbortSignal) => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchStores(signal);
      setStores(data);
      setSelected(current => current
        ? data.find(store => store.storeId === current.storeId) ?? null
        : data[0] ?? null);
    } catch (loadError) {
      if (!signal?.aborted) setError(apiErrorMessage(loadError, 'Failed to load stores.'));
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  };

  useEffect(() => {
    const controller = new AbortController();
    void Promise.resolve().then(() => loadStores(controller.signal));
    return () => controller.abort();
  }, []);

  const filteredStores = useMemo(() => stores.filter(store => {
    const query = search.trim().toLowerCase();
    const matchesSearch = !query || [store.storeName, store.storeCode, store.region, store.address]
      .some(value => value?.toLowerCase().includes(query));
    const matchesStatus = statusFilter === 'ALL'
      || (statusFilter === 'ACTIVE' ? store.isActive === true : store.isActive === false);
    return matchesSearch && matchesStatus;
  }), [search, statusFilter, stores]);

  const selectStore = async (store: StoreResponse) => {
    setSelected(store);
    setDetailError(null);
    setDetailLoading(true);
    try {
      setSelected(await fetchStore(store.storeId));
    } catch (loadError) {
      setDetailError(apiErrorMessage(loadError, 'Failed to load store details.'));
    } finally {
      setDetailLoading(false);
    }
  };

  const openCreate = () => {
    setEditingId(null);
    setForm({ ...emptyForm });
    setDetailError(null);
    setSuccess(null);
  };

  const openEdit = () => {
    if (!selected) return;
    setEditingId(selected.storeId);
    setForm(toForm(selected));
    setDetailError(null);
    setSuccess(null);
  };

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!form) return;
    const validationError = validate(form);
    if (validationError) {
      setDetailError(validationError);
      return;
    }
    setSaving(true);
    setDetailError(null);
    setSuccess(null);
    try {
      const request = toRequest(form);
      const saved = editingId
        ? await updateStore(editingId, request)
        : await createStore(request);
      setStores(current => editingId
        ? current.map(store => store.storeId === saved.storeId ? saved : store)
        : [...current, saved]);
      setSelected(saved);
      setForm(null);
      setEditingId(null);
      setSuccess(editingId ? 'Store updated successfully.' : 'Store created successfully.');
    } catch (saveError) {
      setDetailError(storeSaveErrorMessage(saveError, editingId ? 'update' : 'create'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="mx-auto max-w-7xl px-5 pb-20 pt-24">
        <header className="mb-10 flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <SectionLabel className="mb-4">Store Management</SectionLabel>
            <h1 className="font-space text-3xl font-semibold text-lt-text sm:text-5xl" style={{ letterSpacing: '-0.04em' }}>Manage stores.</h1>
            <p className="mt-3 text-lt-muted">Create and maintain stores in your organization.</p>
          </div>
          <button type="button" onClick={openCreate} className="inline-flex items-center justify-center gap-2 rounded-full bg-[#e8702a] px-6 py-3 font-medium text-white transition-colors hover:bg-[#d2611f]">
            <Plus className="h-4 w-4" /> Add Store
          </button>
        </header>

        {success && <div role="status" className="mb-6 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700">{success}</div>}
        {error && <div role="alert" className="mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">{error}<button type="button" onClick={() => void loadStores()} className="ml-3 font-medium underline">Retry</button></div>}

        <div className="mb-7 flex flex-col gap-3 sm:flex-row">
          <input aria-label="Search stores" value={search} onChange={event => setSearch(event.target.value)} placeholder="Search by name, code, region, or address..." className="min-w-0 flex-1 rounded-xl border border-lt-border bg-lt-surface px-4 py-3 text-sm text-lt-text outline-none transition focus:border-[#e8702a]/50 focus:ring-2 focus:ring-[#e8702a]/10" />
          <div className="flex gap-2">
            {(['ALL', 'ACTIVE', 'INACTIVE'] as const).map(status => <button key={status} type="button" onClick={() => setStatusFilter(status)} className={`rounded-full px-4 py-2 text-xs font-medium transition ${statusFilter === status ? 'bg-[#e8702a] text-white' : 'border border-lt-border bg-lt-surface text-lt-muted hover:text-lt-text'}`}>{status}</button>)}
          </div>
        </div>

        <div className="grid gap-6 lg:grid-cols-[minmax(0,1.4fr)_minmax(300px,0.8fr)]">
          <section aria-label="Store list">
            {loading && <div role="status" className="lt-card p-12 text-center text-lt-muted">Loading stores...</div>}
            {!loading && !error && filteredStores.length === 0 && <div className="lt-card p-12 text-center"><Building2 className="mx-auto mb-3 h-8 w-8 text-lt-dim" /><p className="font-medium text-lt-text">No stores found.</p><p className="mt-2 text-sm text-lt-muted">Create a store or adjust the filters.</p></div>}
            {!loading && <div className="grid gap-3 sm:grid-cols-2">{filteredStores.map(store => <button type="button" key={store.storeId} onClick={() => void selectStore(store)} className={`lt-card p-5 text-left transition ${selected?.storeId === store.storeId ? 'border-[#e8702a]/50 ring-2 ring-[#e8702a]/10' : 'lt-card-link'}`}>
              <div className="mb-3 flex items-start justify-between gap-3"><span className="rounded-lg bg-lt-elevated p-2 text-lt-muted"><Building2 className="h-4 w-4" /></span><StatusBadge active={store.isActive} /></div>
              <h2 className="font-space text-lg font-semibold text-lt-text">{store.storeName}</h2>
              <p className="mt-1 font-mono text-xs text-lt-muted">{store.storeCode || 'No store code'}</p>
              <p className="mt-3 line-clamp-2 text-sm text-lt-muted">{store.region || store.address || 'No location details'}</p>
            </button>)}</div>}
          </section>

          <aside className="lt-card h-fit p-6 lg:sticky lg:top-24">
            {detailLoading ? <p role="status" className="py-8 text-center text-lt-muted">Loading store details...</p> : form ? <StoreForm form={form} editing={Boolean(editingId)} saving={saving} error={detailError} onChange={setForm} onCancel={() => { setForm(null); setEditingId(null); setDetailError(null); }} onSubmit={submit} /> : selected ? <StoreDetail store={selected} error={detailError} onEdit={openEdit} /> : <div className="py-8 text-center"><Building2 className="mx-auto mb-3 h-8 w-8 text-lt-dim" /><p className="text-lt-muted">Select a store to view details.</p></div>}
          </aside>
        </div>
      </main>
    </div>
  );
};

function StoreDetail({ store, error, onEdit }: { store: StoreResponse; error: string | null; onEdit: () => void }) {
  return <div>
    <div className="mb-6 flex items-start justify-between gap-3"><div><SectionLabel className="mb-3">Store Detail</SectionLabel><h2 className="font-space text-2xl font-semibold text-lt-text">{store.storeName}</h2></div><StatusBadge active={store.isActive} /></div>
    {error && <p role="alert" className="mb-4 text-sm text-red-600">{error}</p>}
    <dl className="space-y-4 text-sm">
      <Detail label="Store code" value={store.storeCode} />
      <Detail label="Region" value={store.region} />
      <Detail label="Address" value={store.address} />
      <Detail label="GPS coordinates" value={store.gpsLat === null || store.gpsLong === null ? null : `${store.gpsLat}, ${store.gpsLong}`} />
      <Detail label="Owner" value={store.ownerName} />
      <Detail label="Owner phone" value={store.ownerPhone} />
    </dl>
    <div className={`mt-6 rounded-xl border px-4 py-3 text-xs ${store.isActive ? 'border-green-200 bg-green-50 text-green-700' : 'border-amber-200 bg-amber-50 text-amber-800'}`}>{store.isActive ? 'This store is available in Planogram Builder and Inspection.' : 'This store is inactive and hidden from new Planogram and Inspection selections.'}</div>
    <button type="button" onClick={onEdit} className="mt-6 inline-flex w-full items-center justify-center gap-2 rounded-full border border-lt-border bg-lt-surface px-5 py-3 text-sm font-medium text-lt-text transition hover:border-[#e8702a]/40"><Pencil className="h-4 w-4" /> Edit Store</button>
  </div>;
}

function StoreForm({ form, editing, saving, error, onChange, onCancel, onSubmit }: { form: StoreFormState; editing: boolean; saving: boolean; error: string | null; onChange: (value: StoreFormState) => void; onCancel: () => void; onSubmit: (event: React.FormEvent) => void }) {
  const field = (key: keyof StoreFormState, value: string | boolean) => onChange({ ...form, [key]: value });
  return <form onSubmit={onSubmit}>
    <div className="mb-5 flex items-center justify-between"><div><SectionLabel className="mb-2">{editing ? 'Edit Store' : 'New Store'}</SectionLabel><h2 className="font-space text-2xl font-semibold text-lt-text">{editing ? 'Update details' : 'Create store'}</h2></div><button aria-label="Close form" type="button" onClick={onCancel} className="rounded-full p-2 text-lt-muted hover:bg-lt-elevated"><X className="h-5 w-5" /></button></div>
    {error && <p role="alert" className="mb-4 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
    <div className="space-y-4">
      <Input label="Store Name *" value={form.storeName} maxLength={255} onChange={value => field('storeName', value)} />
      <Input label="Store Code" value={form.storeCode} maxLength={100} onChange={value => field('storeCode', value)} placeholder="Unique within your organization" />
      <Input label="Address" value={form.address} maxLength={500} onChange={value => field('address', value)} />
      <Input label="Region" value={form.region} maxLength={150} onChange={value => field('region', value)} />
      <div className="grid grid-cols-2 gap-3"><Input label="Latitude" type="number" value={form.gpsLat} onChange={value => field('gpsLat', value)} placeholder="-90 to 90" /><Input label="Longitude" type="number" value={form.gpsLong} onChange={value => field('gpsLong', value)} placeholder="-180 to 180" /></div>
      <Input label="Owner Name" value={form.ownerName} maxLength={150} onChange={value => field('ownerName', value)} />
      <Input label="Owner Phone" value={form.ownerPhone} maxLength={30} onChange={value => field('ownerPhone', value)} />
      <label className="flex items-center justify-between rounded-xl border border-lt-border px-4 py-3"><span><span className="block text-sm font-medium text-lt-text">Active store</span><span className="text-xs text-lt-muted">Inactive stores are retained but unavailable for new operations.</span></span><input type="checkbox" checked={form.isActive} onChange={event => field('isActive', event.target.checked)} className="h-4 w-4 accent-[#e8702a]" /></label>
    </div>
    <div className="mt-6 flex gap-3"><button type="button" onClick={onCancel} disabled={saving} className="flex-1 rounded-full border border-lt-border px-4 py-3 text-sm font-medium text-lt-muted disabled:opacity-50"><RefreshCw className="mr-2 inline h-4 w-4" />Cancel</button><button type="submit" disabled={saving} className="flex-1 rounded-full bg-[#e8702a] px-4 py-3 text-sm font-medium text-white disabled:opacity-50"><Save className="mr-2 inline h-4 w-4" />{saving ? 'Saving...' : 'Save Store'}</button></div>
  </form>;
}

function Input({ label, value, onChange, type = 'text', maxLength, placeholder }: { label: string; value: string; onChange: (value: string) => void; type?: string; maxLength?: number; placeholder?: string }) {
  return <label className="block"><span className="mb-1.5 block text-xs font-medium text-lt-muted">{label}</span><input type={type} step={type === 'number' ? 'any' : undefined} value={value} maxLength={maxLength} placeholder={placeholder} onChange={event => onChange(event.target.value)} className="w-full rounded-xl border border-lt-border bg-lt-surface px-3.5 py-2.5 text-sm text-lt-text outline-none transition focus:border-[#e8702a]/50 focus:ring-2 focus:ring-[#e8702a]/10" /></label>;
}

function Detail({ label, value }: { label: string; value: string | null }) {
  return <div><dt className="text-xs text-lt-dim">{label}</dt><dd className="mt-1 flex items-start gap-2 font-medium text-lt-text">{label === 'Address' && <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-lt-muted" />}{value || 'Not provided'}</dd></div>;
}

function StatusBadge({ active }: { active: boolean | null }) {
  const label = active === null ? 'UNKNOWN' : active ? 'ACTIVE' : 'INACTIVE';
  return <span className={`rounded-full px-2.5 py-1 text-[9px] font-semibold tracking-wider ${active ? 'bg-green-100 text-green-700' : 'bg-lt-elevated text-lt-muted'}`}>{label}</span>;
}

function toForm(store: StoreResponse): StoreFormState {
  return { storeCode: store.storeCode ?? '', storeName: store.storeName ?? '', address: store.address ?? '', region: store.region ?? '', gpsLat: store.gpsLat?.toString() ?? '', gpsLong: store.gpsLong?.toString() ?? '', ownerName: store.ownerName ?? '', ownerPhone: store.ownerPhone ?? '', isActive: store.isActive !== false };
}

function toRequest(form: StoreFormState): StoreRequest {
  const optional = (value: string) => value.trim() || null;
  return { storeCode: optional(form.storeCode), storeName: form.storeName.trim(), address: optional(form.address), region: optional(form.region), gpsLat: form.gpsLat.trim() ? Number(form.gpsLat) : null, gpsLong: form.gpsLong.trim() ? Number(form.gpsLong) : null, ownerName: optional(form.ownerName), ownerPhone: optional(form.ownerPhone), isActive: form.isActive };
}

function validate(form: StoreFormState): string | null {
  if (!form.storeName.trim()) return 'Store Name is required.';
  const latitude = form.gpsLat.trim() ? Number(form.gpsLat) : null;
  const longitude = form.gpsLong.trim() ? Number(form.gpsLong) : null;
  if (latitude !== null && (!Number.isFinite(latitude) || latitude < -90 || latitude > 90)) return 'Latitude must be between -90 and 90.';
  if (longitude !== null && (!Number.isFinite(longitude) || longitude < -180 || longitude > 180)) return 'Longitude must be between -180 and 180.';
  if ((latitude === null) !== (longitude === null)) return 'Provide both latitude and longitude, or leave both empty.';
  return null;
}

function storeSaveErrorMessage(error: unknown, operation: 'create' | 'update'): string {
  if (axios.isAxiosError(error) && error.response?.status === 409) {
    return 'Store Code already exists in your organization.';
  }
  if (axios.isAxiosError(error) && error.response?.status === 400) {
    return 'Some store fields are invalid. Check the field lengths and GPS coordinates.';
  }
  return apiErrorMessage(error, `Failed to ${operation} store.`);
}

export default Stores;
