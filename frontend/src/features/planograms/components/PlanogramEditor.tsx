import { useI18n } from "../../../i18n/useI18n";
import Field from "../../../components/ui/Field";
import { t } from "../../../i18n/core";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  Eye,
  Plus,
  Save,
  Trash2,
} from "lucide-react";
import ProductImage from "../../products/components/ProductImage";
import SectionLabel from "../../../components/SectionLabel";
import type usePlanogramEditor from "../hooks/usePlanogramEditor";
import { newRow, type ShelfRow } from "../editor/model";

const inputClass =
  "w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text focus:outline-none focus:border-brand/40 focus:ring-2 focus:ring-brand/10";

type Props = ReturnType<typeof usePlanogramEditor> & { editing: boolean };
export default function PlanogramEditor({
  stores,
  products,
  info,
  setInfo,
  status,
  rows,
  setRows,
  loading,
  submitting,
  error,
  success,
  updateRow,
  addBlock,
  updateBlock,
  removeBlock,
  moveWithinRow,
  moveBetweenRows,
  removeRow,
  submit,
  editing,
}: Props) {
  if (loading)
    return (
      <div className="page-createplanogram min-h-[60vh] bg-lt-bg">
        <p role="status" className="pt-8 text-center text-lt-muted">
          {t("Loading Planogram Builder...")}
        </p>
      </div>
    );

  return (
    <div className="page-createplanogram min-h-[60vh] bg-lt-bg ">
      <main className="pt-8 pb-20 px-5 max-w-7xl mx-auto">
        <SectionLabel className="block mt-6 mb-4">
          {t("Planogram Management")}
        </SectionLabel>
        <h1 className="font-space text-3xl sm:text-3xl font-semibold text-lt-text mb-2">
          {editing ? t("Edit Planogram") : t("Create Planogram")}
        </h1>
        <p className="text-lt-muted mb-8">
          {t(
            "Build shelves top-to-bottom. Blocks are saved left-to-right using 1-based row and order values.",
          )}
        </p>

        {error && (
          <Alert className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
            {error}
          </Alert>
        )}
        {success && (
          <Alert
            tone="success"
            className="mb-5 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700"
          >
            {success}
          </Alert>
        )}

        <form onSubmit={submit}>
          <fieldset
            disabled={submitting}
            className="space-y-6 disabled:opacity-70"
          >
            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-6">
                <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                  1
                </span>
                <h2 className="text-xl font-medium text-lt-text">
                  {t("Planogram information")}
                </h2>
              </div>
              <div className="grid sm:grid-cols-2 gap-5 text-sm text-lt-muted">
                <label className="space-y-2">
                  {t("Store ")}
                  <span className="text-red-500">*</span>
                  <select
                    className={inputClass}
                    required
                    value={info.storeId}
                    onChange={(event) =>
                      setInfo({ ...info, storeId: event.target.value })
                    }
                  >
                    <option value="">{t("Select Store")}</option>
                    {stores.map((store) => (
                      <option key={store.storeId} value={store.storeId}>
                        {store.storeName || store.storeId}
                        {store.storeCode ? ` (${store.storeCode})` : ""}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="space-y-2">
                  {t("Status")}
                  <input className={inputClass} value={t(status)} readOnly />
                  <span className="block text-xs text-lt-dim">
                    {t(
                      "Use lifecycle actions on the Planogram list to change status.",
                    )}
                  </span>
                </label>
                {(
                  [
                    ["code", "Code", 100, true],
                    ["name", "Name", 255, true],
                    ["zoneCode", t("Zone code"), 100, false],
                    ["zoneName", t("Zone name"), 150, false],
                  ] as const
                ).map(([field, label, maxLength, required]) => (
                  <label key={field} className="space-y-2">
                    {t(label)}
                    {required && <span className="text-red-500"> *</span>}
                    <input
                      className={inputClass}
                      required={required}
                      maxLength={maxLength}
                      value={info[field]}
                      onChange={(event) =>
                        setInfo({ ...info, [field]: event.target.value })
                      }
                    />
                  </label>
                ))}
                <Field
                  label={t("Valid from")}
                  type="date"
                  required
                  value={info.validFrom}
                  max={info.validTo || undefined}
                  onChange={(value) =>
                    setInfo((current) => ({ ...current, validFrom: value }))
                  }
                />
                <Field
                  label={t("Valid to")}
                  type="date"
                  value={info.validTo}
                  min={info.validFrom || undefined}
                  onChange={(value) =>
                    setInfo((current) => ({ ...current, validTo: value }))
                  }
                />
                <label className="space-y-2 sm:col-span-2">
                  {t("Description")}
                  <textarea
                    rows={3}
                    className={inputClass}
                    value={info.description}
                    onChange={(event) =>
                      setInfo({ ...info, description: event.target.value })
                    }
                  />
                </label>
              </div>
              {stores.length === 0 && (
                <p className="mt-4 text-sm text-red-600">
                  {t("No active Store is available for this account.")}
                </p>
              )}
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
                <div>
                  <div className="flex items-center gap-3">
                    <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                      2
                    </span>
                    <h2 className="text-xl font-medium text-lt-text">
                      {t("Shelf rows and SKU blocks")}
                    </h2>
                  </div>
                  <p className="text-sm text-lt-muted mt-2">
                    {t(
                      "The same SKU may be added more than once, including on the same shelf.",
                    )}
                  </p>
                </div>
                <Button
                  type="button"
                  onClick={() => setRows((current) => [...current, newRow()])}
                  className="inline-flex items-center justify-center gap-2 rounded-full border border-lt-border px-4 py-2 text-sm text-lt-text"
                >
                  <Plus className="w-4 h-4" /> {t("Add shelf")}
                </Button>
              </div>

              <div className="space-y-5">
                {rows.map((row, rowIndex) => (
                  <div
                    key={row.rowId}
                    className="rounded-2xl border border-lt-border bg-lt-elevated p-4 sm:p-5"
                  >
                    <div className="flex flex-col sm:flex-row sm:items-end gap-3 mb-4">
                      <div className="flex items-center justify-between sm:block">
                        <h3 className="font-medium text-lt-text">
                          {t("Shelf ")}
                          {rowIndex + 1}
                        </h3>
                        <Button
                          type="button"
                          onClick={() => removeRow(rowIndex)}
                          className="sm:hidden text-red-600 text-xs"
                        >
                          {t("Remove shelf")}
                        </Button>
                      </div>
                      <label className="flex-1 text-xs text-lt-muted">
                        {t("Add Product")}
                        <select
                          aria-label={t("Product for shelf {value0}", {
                            value0: rowIndex + 1,
                          })}
                          className={`${inputClass} mt-1`}
                          value={row.selectedProductId}
                          onChange={(event) =>
                            updateRow(row.rowId, (current) => ({
                              ...current,
                              selectedProductId: event.target.value,
                            }))
                          }
                        >
                          <option value="">{t("Choose active Product")}</option>
                          {products.map((product) => (
                            <option
                              key={product.productId}
                              value={product.productId}
                            >
                              {product.productName || product.productId} —{" "}
                              {product.skuCode || product.productId}
                            </option>
                          ))}
                        </select>
                      </label>
                      <Button
                        type="button"
                        disabled={!row.selectedProductId}
                        onClick={() => addBlock(row.rowId)}
                        className="rounded-full bg-brand text-white px-4 py-2.5 text-sm disabled:opacity-40"
                      >
                        <Plus className="inline w-4 h-4 mr-1" />{" "}
                        {t("Add block")}
                      </Button>
                      <Button
                        type="button"
                        onClick={() => removeRow(rowIndex)}
                        className="hidden sm:inline-flex items-center gap-1 rounded-full border border-red-200 text-red-600 px-3 py-2.5 text-xs"
                      >
                        <Trash2 className="w-3.5 h-3.5" /> {t("Shelf")}
                      </Button>
                    </div>

                    {row.blocks.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-lt-border py-7 text-center text-sm text-lt-muted">
                        {t("Empty shelf")}
                      </div>
                    ) : (
                      <div className="flex gap-3 overflow-x-auto pb-2">
                        {row.blocks.map((block, blockIndex) => (
                          <article
                            key={block.blockId}
                            className="w-52 shrink-0 rounded-xl border border-lt-border bg-lt-surface p-3"
                          >
                            <ProductImage
                              src={
                                block.product.thumbnailUrl ||
                                block.product.referenceImageUrl ||
                                block.product.referenceImages?.[0]?.imageUrl
                              }
                              alt={
                                block.product.productName ||
                                t("Product reference")
                              }
                              className="builder-product-image"
                            />
                            <p className="font-medium text-sm text-lt-text truncate">
                              {block.product.productName ||
                                block.product.productId}
                            </p>
                            <p className="text-xs text-lt-muted font-mono truncate">
                              {block.product.skuCode || block.product.productId}
                            </p>
                            <label className="block mt-3 text-[11px] text-lt-muted">
                              {t("Expected quantity")}
                              <input
                                aria-label={t(
                                  "Quantity for block {value0} on shelf {value1}",
                                  {
                                    value0: blockIndex + 1,
                                    value1: rowIndex + 1,
                                  },
                                )}
                                type="number"
                                min={0}
                                step={1}
                                className={`${inputClass} mt-1`}
                                value={block.expectedQuantity}
                                onChange={(event) =>
                                  updateBlock(row.rowId, block.blockId, {
                                    expectedQuantity: event.target.value,
                                  })
                                }
                              />
                            </label>
                            <label className="block mt-2 text-[11px] text-lt-muted">
                              {t("Position note")}
                              <input
                                aria-label={t(
                                  "Position for block {value0} on shelf {value1}",
                                  {
                                    value0: blockIndex + 1,
                                    value1: rowIndex + 1,
                                  },
                                )}
                                maxLength={150}
                                className={`${inputClass} mt-1`}
                                value={block.expectedPosition}
                                onChange={(event) =>
                                  updateBlock(row.rowId, block.blockId, {
                                    expectedPosition: event.target.value,
                                  })
                                }
                              />
                            </label>
                            <div className="grid grid-cols-5 gap-1 mt-3">
                              <Button
                                type="button"
                                aria-label={t("Move block left")}
                                disabled={blockIndex === 0}
                                onClick={() =>
                                  moveWithinRow(row.rowId, blockIndex, -1)
                                }
                                className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                              >
                                <ArrowLeft className="w-3.5 h-3.5 mx-auto" />
                              </Button>
                              <Button
                                type="button"
                                aria-label={t("Move block right")}
                                disabled={blockIndex === row.blocks.length - 1}
                                onClick={() =>
                                  moveWithinRow(row.rowId, blockIndex, 1)
                                }
                                className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                              >
                                <ArrowRight className="w-3.5 h-3.5 mx-auto" />
                              </Button>
                              <Button
                                type="button"
                                aria-label={t("Move block up")}
                                disabled={rowIndex === 0}
                                onClick={() =>
                                  moveBetweenRows(rowIndex, blockIndex, -1)
                                }
                                className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                              >
                                <ArrowUp className="w-3.5 h-3.5 mx-auto" />
                              </Button>
                              <Button
                                type="button"
                                aria-label={t("Move block down")}
                                disabled={rowIndex === rows.length - 1}
                                onClick={() =>
                                  moveBetweenRows(rowIndex, blockIndex, 1)
                                }
                                className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                              >
                                <ArrowDown className="w-3.5 h-3.5 mx-auto" />
                              </Button>
                              <Button
                                type="button"
                                aria-label={t("Delete block")}
                                onClick={() =>
                                  removeBlock(row.rowId, block.blockId)
                                }
                                className="p-2 rounded-lg border border-red-200 text-red-600"
                              >
                                <Trash2 className="w-3.5 h-3.5 mx-auto" />
                              </Button>
                            </div>
                            <p className="mt-2 text-[10px] text-lt-dim">
                              {t("Row ")}
                              {rowIndex + 1} {t("· Order ")}
                              {blockIndex + 1}
                            </p>
                          </article>
                        ))}
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-5">
                <Eye className="w-5 h-5 text-brand" />
                <h2 className="text-xl font-medium text-lt-text">
                  {t("Live layout preview")}
                </h2>
              </div>
              <ShelfPreview rows={rows} />
            </section>

            <div className="flex flex-wrap items-center gap-4">
              <Button
                type="submit"
                disabled={stores.length === 0 || submitting}
                className="inline-flex items-center gap-2 bg-brand hover:bg-brand-hover text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"
              >
                <Save className="w-4 h-4" />
                {submitting
                  ? t("Saving Planogram...")
                  : editing
                    ? t("Save Changes")
                    : t("Create Planogram")}
              </Button>
              <span className="text-sm text-lt-muted">
                {rows.length} {t("shelf")}
                {rows.length === 1 ? "" : t("s")} ·{" "}
                {rows.reduce((sum, row) => sum + row.blocks.length, 0)}{" "}
                {t("block")}
                {rows.reduce((sum, row) => sum + row.blocks.length, 0) === 1
                  ? ""
                  : t("s")}
              </span>
            </div>
          </fieldset>
        </form>
      </main>
    </div>
  );
}

export function ShelfPreview({ rows }: { rows: ShelfRow[] }) {
  useI18n();
  return (
    <div className="space-y-3">
      {rows.map((row, rowIndex) => (
        <div
          key={row.rowId}
          className="rounded-xl border-2 border-[#0F1115]/15 bg-lt-elevated p-3"
        >
          <p className="text-[10px] uppercase tracking-[0.18em] text-lt-dim mb-2">
            {t("Shelf ")}
            {rowIndex + 1}
          </p>
          <div className="flex gap-2 min-h-20 overflow-x-auto">
            {row.blocks.length === 0 ? (
              <div className="flex-1 grid place-items-center text-xs text-lt-dim border border-dashed border-lt-border rounded-lg">
                {t("Empty")}
              </div>
            ) : (
              row.blocks.map((block, blockIndex) => (
                <div
                  key={block.blockId}
                  className="min-w-28 flex-1 max-w-48 rounded-lg bg-white border border-lt-border p-2 text-center"
                >
                  <div className="text-[10px] text-lt-dim">
                    #{blockIndex + 1}
                  </div>
                  <div className="font-medium text-xs text-lt-text truncate mt-1">
                    {block.product.productName || block.product.productId}
                  </div>
                  <div className="text-[10px] font-mono text-lt-muted truncate">
                    {block.product.skuCode || block.product.productId}
                  </div>
                  <div className="mt-1 text-[10px] text-brand">
                    {t("Qty ")}
                    {block.expectedQuantity || "—"}
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      ))}
    </div>
  );
}
