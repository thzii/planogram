import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import { type ShelfRow } from "../editor/model";

export default function ShelfPreview({ rows }: { rows: ShelfRow[] }) {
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
