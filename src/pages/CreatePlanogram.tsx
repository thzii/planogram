import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { createPlanogram } from '../api/planograms';
import type { PlanogramRequest } from '../api/planograms';
import { fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { fetchStores } from '../api/stores';
import type { StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';

type Arrangement = {
  product: ProductResponse;
  expectedQuantity: string;
  expectedRow: string;
  expectedOrder: string;
  expectedPosition: string;
};
const inputClass = 'w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2 text-lt-text';
const optionalText = (value: string) => value === '' ? null : value;
const integer = (value: string, label: string, min: number, max = 2147483647, optional = false): number | null => {
  if (optional && value === '') return null;
  const parsed = Number(value);
  if (value.trim() === '' || !Number.isInteger(parsed) || parsed < min || parsed > max) {
    throw new Error(`${label} must be a whole number between ${min} and ${max}.`);
  }
  return parsed;
};

export default function CreatePlanogram() {
  const navigate = useNavigate();
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [storeLoading, setStoreLoading] = useState(true);
  const [productLoading, setProductLoading] = useState(true);
  const [storeError, setStoreError] = useState<string | null>(null);
  const [productError, setProductError] = useState<string | null>(null);
  const [reload, setReload] = useState(0);
  const [info, setInfo] = useState({ code: '', name: '', storeId: '', brandId: '', zoneCode: '', zoneName: '', validFrom: '', validTo: '', rows: '', columns: '' });
  const [status, setStatus] = useState<PlanogramRequest['status']>('DRAFT');
  const [pickedId, setPickedId] = useState('');
  const [arrangement, setArrangement] = useState<Arrangement[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const submission = useRef<AbortController | null>(null);

  useEffect(() => () => submission.current?.abort(), []);

  useEffect(() => {
    const controller = new AbortController();
    fetchStores(controller.signal).then(data => {
      if (controller.signal.aborted) return;
      if (!Array.isArray(data)) throw new Error('Unexpected store response');
      setStores(data);
      setStoreError(null);
    }).catch(err => {
      if (!controller.signal.aborted) setStoreError(apiErrorMessage(err, 'Failed to load assigned stores.'));
    }).finally(() => { if (!controller.signal.aborted) setStoreLoading(false); });
    fetchProducts(controller.signal).then(data => {
      if (controller.signal.aborted) return;
      if (!Array.isArray(data)) throw new Error('Unexpected product response');
      setProducts(data.filter(product => product.isActive !== false));
      setProductError(null);
    }).catch(err => {
      if (!controller.signal.aborted) setProductError(apiErrorMessage(err, 'Failed to load products.'));
    }).finally(() => { if (!controller.signal.aborted) setProductLoading(false); });
    return () => controller.abort();
  }, [reload]);

  const retry = () => {
    setStoreLoading(true);
    setProductLoading(true);
    setReload(value => value + 1);
  };
  const availableProducts = products.filter(product => !arrangement.some(entry => entry.product.productId === product.productId));
  const addProduct = () => {
    const product = availableProducts.find(item => item.productId === pickedId);
    if (!product) return;
    setArrangement(entries => entries.some(entry => entry.product.productId === product.productId) ? entries : [...entries, {
      product, expectedQuantity: '', expectedRow: '', expectedOrder: '', expectedPosition: '',
    }]);
    setPickedId('');
  };
  const updateEntry = (id: string, field: keyof Omit<Arrangement, 'product'>, value: string) => {
    setArrangement(entries => entries.map(entry => entry.product.productId === id ? { ...entry, [field]: value } : entry));
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submission.current) return;
    setError(null);
    let request: PlanogramRequest;
    try {
      if (!info.code.trim() || !info.name.trim()) throw new Error('Code and name are required.');
      if (storeLoading || storeError || !stores.some(store => store.storeId === info.storeId)) throw new Error('Select an available assigned store.');
      if (info.validFrom && info.validTo && info.validFrom > info.validTo) throw new Error('Valid from cannot be after valid to.');
      if (new Set(arrangement.map(entry => entry.product.productId)).size !== arrangement.length) throw new Error('Each product can appear only once.');
      request = {
        storeId: info.storeId, brandId: optionalText(info.brandId), code: info.code, name: info.name,
        zoneCode: optionalText(info.zoneCode), zoneName: optionalText(info.zoneName),
        validFrom: optionalText(info.validFrom), validTo: optionalText(info.validTo), status,
        layout: { rows: integer(info.rows, 'Rows', 1, 100)!, columns: integer(info.columns, 'Columns', 1, 100)! },
        products: arrangement.map(entry => ({
          productId: entry.product.productId,
          expectedQuantity: integer(entry.expectedQuantity, 'Quantity', 0, undefined, true),
          expectedRow: integer(entry.expectedRow, 'Expected row', 1, undefined, true),
          expectedOrder: integer(entry.expectedOrder, 'Expected order', 1, undefined, true),
          expectedPosition: optionalText(entry.expectedPosition),
        })),
      };
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Check the form values.');
      return;
    }
    const controller = new AbortController();
    submission.current = controller;
    setSubmitting(true);
    try {
      const id = await createPlanogram(request, controller.signal);
      if (!controller.signal.aborted) navigate(`/planograms/${encodeURIComponent(id)}`);
    } catch (err) {
      if (!controller.signal.aborted) setError(apiErrorMessage(err, err instanceof Error ? err.message : 'Failed to create planogram.'));
    } finally {
      if (!controller.signal.aborted) {
        submission.current = null;
        setSubmitting(false);
      }
    }
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5 max-w-6xl mx-auto">
        <Link to="/planograms" className="text-[#e8702a]">Back to Planograms</Link>
        <SectionLabel className="block mt-6 mb-4">Planograms</SectionLabel>
        <h1 className="font-space text-3xl sm:text-4xl font-semibold text-lt-text mb-8">Create Planogram</h1>
        <form onSubmit={submit}>
          <fieldset disabled={submitting} className="space-y-6 disabled:opacity-70">
            <section className="lt-card p-6">
              <h2 className="text-xl font-medium text-lt-text mb-5">Planogram information</h2>
              <div className="grid sm:grid-cols-2 gap-4 text-sm text-lt-muted">
                {([
                  ['code', 'Code', 100], ['name', 'Name', 255], ['zoneCode', 'Zone code (optional)', 100],
                  ['zoneName', 'Zone name (optional)', 255], ['brandId', 'Brand ID (optional)', 36],
                ] as const).map(([field, label, maxLength]) => (
                  <label key={field} className="space-y-2">{label}
                    <input className={inputClass} value={info[field]} maxLength={maxLength} required={field === 'code' || field === 'name'} onChange={event => setInfo({ ...info, [field]: event.target.value })} />
                  </label>
                ))}
                <label className="space-y-2">Store
                  <select className={inputClass} required value={info.storeId} disabled={storeLoading || !!storeError} onChange={event => setInfo({ ...info, storeId: event.target.value })}>
                    <option value="">Select assigned store</option>
                    {stores.map(store => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeId} {store.storeCode ? `(${store.storeCode})` : ''}</option>)}
                  </select>
                </label>
                <label className="space-y-2">Status
                  <select className={inputClass} value={status} onChange={event => setStatus(event.target.value as PlanogramRequest['status'])}>
                    {(['DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED'] as const).map(value => <option key={value}>{value}</option>)}
                  </select>
                </label>
                {(['validFrom', 'validTo'] as const).map(field => <label key={field} className="space-y-2">{field === 'validFrom' ? 'Valid from (optional)' : 'Valid to (optional)'}
                  <input type="date" className={inputClass} value={info[field]} onChange={event => setInfo({ ...info, [field]: event.target.value })} />
                </label>)}
                {(['rows', 'columns'] as const).map(field => <label key={field} className="space-y-2">Layout {field}
                  <input type="number" min={1} max={100} step={1} required className={inputClass} value={info[field]} onChange={event => setInfo({ ...info, [field]: event.target.value })} />
                </label>)}
              </div>
              {storeLoading && <p role="status" className="mt-4 text-lt-muted">Loading assigned stores...</p>}
              {storeError && <p role="alert" className="mt-4 text-red-600">{storeError}</p>}
              {!storeLoading && !storeError && stores.length === 0 && <p className="mt-4 text-lt-muted">No assigned stores are available. A store is required to create a planogram.</p>}
            </section>
            <section className="lt-card p-6">
              <h2 className="text-xl font-medium text-lt-text mb-3">Products and expected arrangement</h2>
              <p className="text-sm text-lt-muted mb-5">Quantity, row, order and position are optional. Quantity accepts zero. Position is saved as text. Layout rows and columns are separate metadata.</p>
              {productLoading ? <p role="status" className="text-lt-muted">Loading products...</p> : productError ? <p role="alert" className="text-red-600">{productError}</p> : products.length === 0 ? <p className="text-lt-muted">No available products. You can create a planogram without products.</p> : (
                <div className="flex flex-wrap gap-3 mb-5">
                  <label className="flex-1 min-w-48 text-sm text-lt-muted">Select product
                    <select className={inputClass} value={pickedId} onChange={event => setPickedId(event.target.value)}>
                      <option value="">{availableProducts.length ? 'Choose a product' : 'All available products selected'}</option>
                      {availableProducts.map(product => <option key={product.productId} value={product.productId}>{product.productName || product.productId} — {product.skuCode || product.itemCode || product.productId}</option>)}
                    </select>
                  </label>
                  <button type="button" disabled={!availableProducts.some(product => product.productId === pickedId)} onClick={addProduct} className="self-end px-5 py-2 rounded-full border border-lt-border text-lt-text disabled:opacity-40">Add product</button>
                </div>
              )}
              {arrangement.length === 0 ? <p className="text-sm text-lt-muted mt-4">No products selected. The backend allows an empty product list.</p> : (
                <div className="overflow-x-auto">
                  <table className="w-full text-sm text-left text-lt-text">
                    <thead><tr>{['Product', 'Quantity', 'Expected row', 'Expected order', 'Position (text)', ''].map((title, index) => <th key={index} className="p-2 font-medium">{title}</th>)}</tr></thead>
                    <tbody>{arrangement.map(entry => <tr key={entry.product.productId} className="border-t border-lt-border">
                      <td className="p-2 min-w-48">{entry.product.productName || entry.product.productId}<span className="block text-xs text-lt-muted">{entry.product.skuCode || entry.product.itemCode || entry.product.productId}</span></td>
                      {(['expectedQuantity', 'expectedRow', 'expectedOrder', 'expectedPosition'] as const).map(field => <td key={field} className="p-2 min-w-32">
                        <input aria-label={`${field} for ${entry.product.productName || entry.product.productId}`} type={field === 'expectedPosition' ? 'text' : 'number'} min={field === 'expectedQuantity' ? 0 : 1} max={field === 'expectedPosition' ? undefined : 2147483647} maxLength={field === 'expectedPosition' ? 100 : undefined} step={1} className={inputClass} value={entry[field]} onChange={event => updateEntry(entry.product.productId, field, event.target.value)} />
                      </td>)}
                      <td className="p-2"><button type="button" aria-label={`Remove ${entry.product.productName || entry.product.productId}`} className="text-[#e8702a]" onClick={() => setArrangement(entries => entries.filter(item => item.product.productId !== entry.product.productId))}>Remove</button></td>
                    </tr>)}</tbody>
                  </table>
                </div>
              )}
              {productError && <p className="mt-3 text-sm text-lt-muted">You may retry loading products or create with the current selection.</p>}
            </section>
            {(storeError || productError) && <button type="button" onClick={retry} disabled={storeLoading || productLoading} className="text-[#e8702a]">Retry loading stores and products</button>}
            {error && <p role="alert" className="text-red-600">{error} <Link to="/planograms" className="underline">View planograms</Link></p>}
            <button type="submit" disabled={storeLoading || !!storeError || stores.length === 0} className="bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium disabled:opacity-40">{submitting ? 'Creating planogram...' : 'Create Planogram'}</button>
          </fieldset>
        </form>
      </main>
    </div>
  );
}
