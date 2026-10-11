import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowDown, ArrowLeft, ArrowRight, ArrowUp, Eye, Plus, Save, Trash2 } from 'lucide-react';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { createPlanogram, fetchPlanogram, updatePlanogram } from '../api/planograms';
import type { PlanogramRequest, PlanogramResponse } from '../api/planograms';
import { fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { fetchStores } from '../api/stores';
import type { StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';

type ShelfBlock = {
  blockId: string;
  product: ProductResponse;
  expectedQuantity: string;
  expectedPosition: string;
};

type ShelfRow = {
  rowId: string;
  selectedProductId: string;
  blocks: ShelfBlock[];
};

const inputClass = 'w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10';
const newRow = (): ShelfRow => ({ rowId: crypto.randomUUID(), selectedProductId: '', blocks: [] });
const optionalText = (value: string) => value.trim() || null;
const quantity = (value: string): number => {
  const parsed = Number(value);
  if (value.trim() === '' || !Number.isInteger(parsed) || parsed < 0 || parsed > 2147483647) {
    throw new Error('Expected quantity must be a whole number greater than or equal to 0.');
  }
  return parsed;
};

const responseProduct = (product: PlanogramResponse['products'][number]): ProductResponse => ({
  ...product,
  itemCode: product.itemCode ?? null,
  subCategoryId: product.subCategoryId ?? null,
  subCategoryName: product.subCategoryName ?? null,
  barcode: product.barcode ?? null,
  description: product.description ?? null,
  thumbnailUrl: product.thumbnailUrl ?? null,
  thumbnailObjectKey: product.thumbnailObjectKey ?? null,
  referenceImages: product.referenceImages ?? [],
});

const hydrateRows = (planogram: PlanogramResponse, catalog: ProductResponse[]): ShelfRow[] => {
  const highestBlockRow = Math.max(0, ...planogram.products.map(product => product.expectedRow ?? 0));
  const rowCount = Math.max(1, planogram.layout?.rows ?? 0, highestBlockRow);
  const rows = Array.from({ length: rowCount }, () => newRow());
  [...planogram.products]
    .sort((left, right) => (left.expectedRow ?? 0) - (right.expectedRow ?? 0) ||
      (left.expectedOrder ?? 0) - (right.expectedOrder ?? 0))
    .forEach(item => {
      const rowIndex = (item.expectedRow ?? 1) - 1;
      if (!rows[rowIndex]) return;
      rows[rowIndex].blocks.push({
        blockId: item.planogramProductId || crypto.randomUUID(),
        product: catalog.find(product => product.productId === item.productId) ?? responseProduct(item),
        expectedQuantity: String(item.expectedQuantity ?? 1),
        expectedPosition: item.expectedPosition ?? '',
      });
    });
  return rows;
};

export default function CreatePlanogram() {
  const { id } = useParams<{ id: string }>();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [source, setSource] = useState<PlanogramResponse | null>(null);
  const [info, setInfo] = useState({ code: '', name: '', description: '', storeId: '', zoneCode: '', zoneName: '', validFrom: '', validTo: '' });
  const [status, setStatus] = useState<PlanogramRequest['status']>('DRAFT');
  const [rows, setRows] = useState<ShelfRow[]>([newRow()]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const submission = useRef<AbortController | null>(null);

  useEffect(() => () => submission.current?.abort(), []);

  useEffect(() => {
    const controller = new AbortController();
    const planogramRequest = id ? fetchPlanogram(id, controller.signal) : Promise.resolve(null);
    Promise.all([fetchStores(controller.signal), fetchProducts(controller.signal), planogramRequest])
      .then(([storeData, productData, planogram]) => {
        if (controller.signal.aborted) return;
        const activeProducts = productData.filter(product => product.isActive !== false);
        setStores(storeData.filter(store => store.isActive !== false));
        setProducts(activeProducts);
        if (planogram) {
          setSource(planogram);
          setInfo({
            code: planogram.code ?? '', name: planogram.name ?? '', description: planogram.description ?? '',
            storeId: planogram.storeId ?? '', zoneCode: planogram.zoneCode ?? '', zoneName: planogram.zoneName ?? '',
            validFrom: planogram.validFrom ?? '', validTo: planogram.validTo ?? '',
          });
          setStatus(planogram.status as PlanogramRequest['status']);
          setRows(hydrateRows(planogram, activeProducts));
        }
      })
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load Planogram Builder data.')); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [id]);

  const updateRow = (rowId: string, updater: (row: ShelfRow) => ShelfRow) => {
    setRows(current => current.map(row => row.rowId === rowId ? updater(row) : row));
  };

  const addBlock = (rowId: string) => {
    setError(null);
    updateRow(rowId, row => {
      const product = products.find(item => item.productId === row.selectedProductId);
      if (!product) return row;
      return {
        ...row,
        selectedProductId: '',
        blocks: [...row.blocks, { blockId: crypto.randomUUID(), product, expectedQuantity: '1', expectedPosition: '' }],
      };
    });
  };

  const updateBlock = (rowId: string, blockId: string, patch: Partial<Pick<ShelfBlock, 'expectedQuantity' | 'expectedPosition'>>) => {
    updateRow(rowId, row => ({ ...row, blocks: row.blocks.map(block => block.blockId === blockId ? { ...block, ...patch } : block) }));
  };

  const removeBlock = (rowId: string, blockId: string) => {
    updateRow(rowId, row => ({ ...row, blocks: row.blocks.filter(block => block.blockId !== blockId) }));
  };

  const moveWithinRow = (rowId: string, blockIndex: number, direction: -1 | 1) => {
    updateRow(rowId, row => {
      const target = blockIndex + direction;
      if (target < 0 || target >= row.blocks.length) return row;
      const blocks = [...row.blocks];
      [blocks[blockIndex], blocks[target]] = [blocks[target], blocks[blockIndex]];
      return { ...row, blocks };
    });
  };

  const moveBetweenRows = (rowIndex: number, blockIndex: number, direction: -1 | 1) => {
    const targetRow = rowIndex + direction;
    if (targetRow < 0 || targetRow >= rows.length) return;
    setRows(current => {
      const next = current.map(row => ({ ...row, blocks: [...row.blocks] }));
      const [block] = next[rowIndex].blocks.splice(blockIndex, 1);
      next[targetRow].blocks.push(block);
      return next;
    });
  };

  const removeRow = (rowIndex: number) => {
    if (rows.length === 1) return setError('A Planogram must contain at least one shelf.');
    if (rows[rowIndex].blocks.length > 0) return setError('Remove or move all SKU blocks before deleting this shelf.');
    setRows(current => current.filter((_, index) => index !== rowIndex));
    setError(null);
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submission.current) return;
    setError(null);
    setSuccess(null);
    let request: PlanogramRequest;
    try {
      if (!info.code.trim() || !info.name.trim()) throw new Error('Code and Name are required.');
      if (!info.validFrom) throw new Error('Valid from is required.');
      if (!stores.some(store => store.storeId === info.storeId)) throw new Error('Select an active Store available to this account.');
      if (info.validTo && info.validFrom > info.validTo) throw new Error('Valid from cannot be after Valid to.');
      const blocks = rows.flatMap((row, rowIndex) => row.blocks.map((block, orderIndex) => ({
        productId: block.product.productId,
        expectedQuantity: quantity(block.expectedQuantity),
        expectedRow: rowIndex + 1,
        expectedOrder: orderIndex + 1,
        expectedPosition: optionalText(block.expectedPosition),
      })));
      request = {
        storeId: info.storeId, code: info.code.trim(), name: info.name.trim(),
        description: optionalText(info.description), zoneCode: optionalText(info.zoneCode), zoneName: optionalText(info.zoneName),
        validFrom: info.validFrom, validTo: optionalText(info.validTo), status,
        layout: { rows: rows.length, columns: Math.max(1, ...rows.map(row => row.blocks.length)) },
        products: blocks,
        competitorProducts: source?.competitorProducts.map(item => item.competitorProductId) ?? [],
        kpiRules: source?.kpiRules ?? {},
        targetMetrics: source?.targetMetrics ?? {},
      };
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Check the Planogram values.');
      return;
    }

    const controller = new AbortController();
    submission.current = controller;
    setSubmitting(true);
    try {
      const planogramId = id
        ? (await updatePlanogram(id, request, controller.signal)).planogramId
        : await createPlanogram(request, controller.signal);
      if (!controller.signal.aborted) {
        setSuccess(editing ? 'Planogram updated.' : 'Planogram created.');
        navigate(`/planograms/${encodeURIComponent(planogramId)}`);
      }
    } catch (err) {
      if (!controller.signal.aborted) setError(apiErrorMessage(err, `Failed to ${editing ? 'update' : 'create'} Planogram. No success was reported.`));
    } finally {
      submission.current = null;
      if (!controller.signal.aborted) setSubmitting(false);
    }
  };

  if (loading) return <div className="min-h-screen bg-lt-bg"><Navbar /><p role="status" className="pt-32 text-center text-lt-muted">Loading Planogram Builder...</p></div>;

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="pt-24 pb-20 px-5 max-w-7xl mx-auto">
        <Link to={id ? `/planograms/${encodeURIComponent(id)}` : '/planograms'} className="inline-flex items-center gap-2 text-[#e8702a] text-sm"><ArrowLeft className="w-4 h-4" /> Back to Planograms</Link>
        <SectionLabel className="block mt-6 mb-4">Planogram Management</SectionLabel>
        <h1 className="font-space text-3xl sm:text-4xl font-semibold text-lt-text mb-2">{editing ? 'Edit Planogram' : 'Create Planogram'}</h1>
        <p className="text-lt-muted mb-8">Build shelves top-to-bottom. Blocks are saved left-to-right using 1-based row and order values.</p>

        {error && <p role="alert" className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">{error}</p>}
        {success && <p role="status" className="mb-5 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700">{success}</p>}

        <form onSubmit={submit}>
          <fieldset disabled={submitting} className="space-y-6 disabled:opacity-70">
            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-6"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">1</span><h2 className="text-xl font-medium text-lt-text">Planogram information</h2></div>
              <div className="grid sm:grid-cols-2 gap-5 text-sm text-lt-muted">
                <label className="space-y-2">Store <span className="text-red-500">*</span><select className={inputClass} required value={info.storeId} onChange={event => setInfo({ ...info, storeId: event.target.value })}><option value="">Select Store</option>{stores.map(store => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeId}{store.storeCode ? ` (${store.storeCode})` : ''}</option>)}</select></label>
                <label className="space-y-2">Status <select className={inputClass} value={status} onChange={event => setStatus(event.target.value as PlanogramRequest['status'])}>{(['DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED'] as const).map(value => <option key={value}>{value}</option>)}</select></label>
                {([['code', 'Code', 100, true], ['name', 'Name', 255, true], ['zoneCode', 'Zone code', 100, false], ['zoneName', 'Zone name', 150, false]] as const).map(([field, label, maxLength, required]) => <label key={field} className="space-y-2">{label}{required && <span className="text-red-500"> *</span>}<input className={inputClass} required={required} maxLength={maxLength} value={info[field]} onChange={event => setInfo({ ...info, [field]: event.target.value })} /></label>)}
                <label className="space-y-2">Valid from <span className="text-red-500">*</span><input type="date" required className={inputClass} value={info.validFrom} onChange={event => setInfo({ ...info, validFrom: event.target.value })} /></label>
                <label className="space-y-2">Valid to<input type="date" className={inputClass} value={info.validTo} onChange={event => setInfo({ ...info, validTo: event.target.value })} /></label>
                <label className="space-y-2 sm:col-span-2">Description<textarea rows={3} className={inputClass} value={info.description} onChange={event => setInfo({ ...info, description: event.target.value })} /></label>
              </div>
              {stores.length === 0 && <p className="mt-4 text-sm text-red-600">No active Store is available for this account.</p>}
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6"><div><div className="flex items-center gap-3"><span className="w-8 h-8 rounded-full bg-[#e8702a] text-white grid place-items-center font-semibold">2</span><h2 className="text-xl font-medium text-lt-text">Shelf rows and SKU blocks</h2></div><p className="text-sm text-lt-muted mt-2">The same SKU may be added more than once, including on the same shelf.</p></div><button type="button" onClick={() => setRows(current => [...current, newRow()])} className="inline-flex items-center justify-center gap-2 rounded-full border border-lt-border px-4 py-2 text-sm text-lt-text"><Plus className="w-4 h-4" /> Add shelf</button></div>

              <div className="space-y-5">{rows.map((row, rowIndex) => <div key={row.rowId} className="rounded-2xl border border-lt-border bg-lt-elevated p-4 sm:p-5">
                <div className="flex flex-col sm:flex-row sm:items-end gap-3 mb-4"><div className="flex items-center justify-between sm:block"><h3 className="font-medium text-lt-text">Shelf {rowIndex + 1}</h3><button type="button" onClick={() => removeRow(rowIndex)} className="sm:hidden text-red-600 text-xs">Remove shelf</button></div><label className="flex-1 text-xs text-lt-muted">Add Product<select aria-label={`Product for shelf ${rowIndex + 1}`} className={`${inputClass} mt-1`} value={row.selectedProductId} onChange={event => updateRow(row.rowId, current => ({ ...current, selectedProductId: event.target.value }))}><option value="">Choose active Product</option>{products.map(product => <option key={product.productId} value={product.productId}>{product.productName || product.productId} — {product.skuCode || product.productId}</option>)}</select></label><button type="button" disabled={!row.selectedProductId} onClick={() => addBlock(row.rowId)} className="rounded-full bg-[#0F1115] text-white px-4 py-2.5 text-sm disabled:opacity-40"><Plus className="inline w-4 h-4 mr-1" /> Add block</button><button type="button" onClick={() => removeRow(rowIndex)} className="hidden sm:inline-flex items-center gap-1 rounded-full border border-red-200 text-red-600 px-3 py-2.5 text-xs"><Trash2 className="w-3.5 h-3.5" /> Shelf</button></div>

                {row.blocks.length === 0 ? <div className="rounded-xl border border-dashed border-lt-border py-7 text-center text-sm text-lt-muted">Empty shelf</div> : <div className="flex gap-3 overflow-x-auto pb-2">{row.blocks.map((block, blockIndex) => <article key={block.blockId} className="w-52 shrink-0 rounded-xl border border-lt-border bg-lt-surface p-3">
                  <div className="h-24 rounded-lg bg-white/60 mb-3">{(block.product.thumbnailUrl || block.product.referenceImageUrl) ? <MediaImage src={block.product.thumbnailUrl || block.product.referenceImageUrl!} alt={block.product.productName || 'Product'} className="w-full h-full object-contain" /> : <div className="h-full grid place-items-center text-xs text-lt-dim">No image</div>}</div>
                  <p className="font-medium text-sm text-lt-text truncate">{block.product.productName || block.product.productId}</p><p className="text-xs text-lt-muted font-mono truncate">{block.product.skuCode || block.product.productId}</p>
                  <label className="block mt-3 text-[11px] text-lt-muted">Expected quantity<input aria-label={`Quantity for block ${blockIndex + 1} on shelf ${rowIndex + 1}`} type="number" min={0} step={1} className={`${inputClass} mt-1`} value={block.expectedQuantity} onChange={event => updateBlock(row.rowId, block.blockId, { expectedQuantity: event.target.value })} /></label>
                  <label className="block mt-2 text-[11px] text-lt-muted">Position note<input aria-label={`Position for block ${blockIndex + 1} on shelf ${rowIndex + 1}`} maxLength={150} className={`${inputClass} mt-1`} value={block.expectedPosition} onChange={event => updateBlock(row.rowId, block.blockId, { expectedPosition: event.target.value })} /></label>
                  <div className="grid grid-cols-5 gap-1 mt-3"><button type="button" aria-label="Move block left" disabled={blockIndex === 0} onClick={() => moveWithinRow(row.rowId, blockIndex, -1)} className="p-2 rounded-lg border border-lt-border disabled:opacity-25"><ArrowLeft className="w-3.5 h-3.5 mx-auto" /></button><button type="button" aria-label="Move block right" disabled={blockIndex === row.blocks.length - 1} onClick={() => moveWithinRow(row.rowId, blockIndex, 1)} className="p-2 rounded-lg border border-lt-border disabled:opacity-25"><ArrowRight className="w-3.5 h-3.5 mx-auto" /></button><button type="button" aria-label="Move block up" disabled={rowIndex === 0} onClick={() => moveBetweenRows(rowIndex, blockIndex, -1)} className="p-2 rounded-lg border border-lt-border disabled:opacity-25"><ArrowUp className="w-3.5 h-3.5 mx-auto" /></button><button type="button" aria-label="Move block down" disabled={rowIndex === rows.length - 1} onClick={() => moveBetweenRows(rowIndex, blockIndex, 1)} className="p-2 rounded-lg border border-lt-border disabled:opacity-25"><ArrowDown className="w-3.5 h-3.5 mx-auto" /></button><button type="button" aria-label="Delete block" onClick={() => removeBlock(row.rowId, block.blockId)} className="p-2 rounded-lg border border-red-200 text-red-600"><Trash2 className="w-3.5 h-3.5 mx-auto" /></button></div>
                  <p className="mt-2 text-[10px] text-lt-dim">Row {rowIndex + 1} · Order {blockIndex + 1}</p>
                </article>)}</div>}
              </div>)}</div>
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-5"><Eye className="w-5 h-5 text-[#e8702a]" /><h2 className="text-xl font-medium text-lt-text">Live layout preview</h2></div>
              <ShelfPreview rows={rows} />
            </section>

            <div className="flex flex-wrap items-center gap-4"><button type="submit" disabled={stores.length === 0 || submitting} className="inline-flex items-center gap-2 bg-[#e8702a] hover:bg-[#d2611f] text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"><Save className="w-4 h-4" />{submitting ? 'Saving Planogram...' : editing ? 'Save Changes' : 'Create Planogram'}</button><span className="text-sm text-lt-muted">{rows.length} shelf{rows.length === 1 ? '' : 's'} · {rows.reduce((sum, row) => sum + row.blocks.length, 0)} block{rows.reduce((sum, row) => sum + row.blocks.length, 0) === 1 ? '' : 's'}</span></div>
          </fieldset>
        </form>
      </main>
    </div>
  );
}

export function ShelfPreview({ rows }: { rows: ShelfRow[] }) {
  return <div className="space-y-3">{rows.map((row, rowIndex) => <div key={row.rowId} className="rounded-xl border-2 border-[#0F1115]/15 bg-lt-elevated p-3"><p className="text-[10px] uppercase tracking-[0.18em] text-lt-dim mb-2">Shelf {rowIndex + 1}</p><div className="flex gap-2 min-h-20 overflow-x-auto">{row.blocks.length === 0 ? <div className="flex-1 grid place-items-center text-xs text-lt-dim border border-dashed border-lt-border rounded-lg">Empty</div> : row.blocks.map((block, blockIndex) => <div key={block.blockId} className="min-w-28 flex-1 max-w-48 rounded-lg bg-white border border-lt-border p-2 text-center"><div className="text-[10px] text-lt-dim">#{blockIndex + 1}</div><div className="font-medium text-xs text-lt-text truncate mt-1">{block.product.productName || block.product.productId}</div><div className="text-[10px] font-mono text-lt-muted truncate">{block.product.skuCode || block.product.productId}</div><div className="mt-1 text-[10px] text-[#e8702a]">Qty {block.expectedQuantity || '—'}</div></div>)}</div></div>)}</div>;
}
