import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  Plus,
  Trash2,
} from "lucide-react";
import Button from "../../../components/ui/Button";
import { t } from "../../../i18n/core";
import ProductImage from "../../products/components/ProductImage";
import { newRow } from "../editor/model";
import type usePlanogramEditor from "../hooks/usePlanogramEditor";

const inputClass =
  "w-full min-w-0 max-w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text focus:outline-none focus:border-brand/40 focus:ring-2 focus:ring-brand/10";

type Props = Pick<
  ReturnType<typeof usePlanogramEditor> & { editing: boolean },
  | "products"
  | "rows"
  | "setRows"
  | "updateRow"
  | "addBlock"
  | "updateBlock"
  | "removeBlock"
  | "moveWithinRow"
  | "moveBetweenRows"
  | "removeRow"
>;
export default function PlanogramShelfEditor({
  products,
  rows,
  setRows,
  updateRow,
  addBlock,
  updateBlock,
  removeBlock,
  moveWithinRow,
  moveBetweenRows,
  removeRow,
}: Props) {
  return (
    <section className="lt-card p-6 sm:p-8">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
        <div>
          <div className="flex items-center gap-3">
            <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
              2
            </span>
            <h2 className="text-xl font-medium text-lt-text">
              {t("Shelf layout")}
            </h2>
          </div>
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
                    <option key={product.productId} value={product.productId}>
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
                <Plus className="inline w-4 h-4 mr-1" /> {t("Add block")}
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
                      alt={block.product.productName || t("Product reference")}
                      className="builder-product-image"
                    />
                    <p className="font-medium text-sm text-lt-text truncate">
                      {block.product.productName || block.product.productId}
                    </p>
                    <p className="text-xs text-lt-muted font-mono truncate">
                      {block.product.skuCode || block.product.productId}
                    </p>
                    <label className="block mt-3 text-[11px] text-lt-muted">
                      {t("Expected facings")}
                      <span className="block text-[10px] font-normal text-lt-muted">
                        {t(
                          "Visible product fronts; exclude stock behind them.",
                        )}
                      </span>
                      <input
                        aria-label={t(
                          "Facings for block {value0} on shelf {value1}",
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
                    {blockIndex + 1 < row.blocks.length && (
                      <label className="mt-3 flex items-start gap-2 text-xs text-lt-muted">
                        <input
                          type="checkbox"
                          checked={block.adjacentToNext ?? false}
                          onChange={(e) =>
                            updateBlock(row.rowId, block.blockId, {
                              adjacentToNext: e.target.checked,
                            })
                          }
                        />
                        {t("Must be directly beside the next block")}
                      </label>
                    )}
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
                        onClick={() => moveWithinRow(row.rowId, blockIndex, -1)}
                        className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                      >
                        <ArrowLeft className="w-3.5 h-3.5 mx-auto" />
                      </Button>
                      <Button
                        type="button"
                        aria-label={t("Move block right")}
                        disabled={blockIndex === row.blocks.length - 1}
                        onClick={() => moveWithinRow(row.rowId, blockIndex, 1)}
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
                        onClick={() => moveBetweenRows(rowIndex, blockIndex, 1)}
                        className="p-2 rounded-lg border border-lt-border disabled:opacity-25"
                      >
                        <ArrowDown className="w-3.5 h-3.5 mx-auto" />
                      </Button>
                      <Button
                        type="button"
                        aria-label={t("Delete block")}
                        onClick={() => removeBlock(row.rowId, block.blockId)}
                        className="p-2 rounded-lg border border-red-200 text-red-600"
                      >
                        <Trash2 className="w-3.5 h-3.5 mx-auto" />
                      </Button>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </div>
        ))}
      </div>
    </section>
  );
}
