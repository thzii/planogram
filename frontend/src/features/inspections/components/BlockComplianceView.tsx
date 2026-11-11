import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import type {
  ComplianceResult,
  ExpectedBlockResult,
  ObservedBlockResult,
} from "../../../api/inspections";
import SectionLabel from "../../../components/SectionLabel";

export type BlockStatus =
  | "CORRECT"
  | "MISPLACED"
  | "MISSING"
  | "EXTRA"
  | "UNKNOWN"
  | "AMBIGUOUS"
  | "UNAVAILABLE"
  | string;

const statusStyles: Record<string, string> = {
  CORRECT: "border-emerald-300 bg-emerald-50 text-emerald-800",
  MISPLACED: "border-amber-300 bg-amber-50 text-amber-900",
  MISSING: "border-red-300 bg-red-50 text-red-800",
  EXTRA: "border-violet-300 bg-violet-50 text-violet-800",
  UNKNOWN: "border-slate-300 bg-slate-100 text-slate-700",
  AMBIGUOUS: "border-sky-300 bg-sky-50 text-sky-800",
  UNAVAILABLE: "border-zinc-300 bg-zinc-50 text-zinc-700",
};

const StatusBadge = ({ status }: { status: BlockStatus }) => {
  useI18n();
  return (
    <span
      className={`inline-flex rounded-full border px-2 py-0.5 text-[10px] font-semibold tracking-wide ${statusStyles[status] ?? statusStyles.UNAVAILABLE}`}
    >
      {t(status)}
    </span>
  );
};

const value = (input: number | null | undefined) =>
  input == null ? t("Unavailable") : input;

interface Props {
  comparison: ComplianceResult;
  productNameFor: (productId: string | null) => string;
  skuFor: (productId: string | null) => string | null;
  selectedObservedBlockId: string | null;
  onSelectObservedBlock: (blockId: string | null) => void;
}

const explanationFor = (
  expected: ExpectedBlockResult,
  observed: ObservedBlockResult | undefined,
  comparison: ComplianceResult,
) =>
  comparison.matchedBlocks?.find(
    (match) => match.expectedBlockId === expected.expectedBlockId,
  )?.reason ||
  expected.reason ||
  observed?.reason ||
  (expected.status === "CORRECT"
    ? t("SKU, shelf row and block order match.")
    : t("No explanation provided."));

export default function BlockComplianceView({
  comparison,
  productNameFor,
  skuFor,
  selectedObservedBlockId,
  onSelectObservedBlock,
}: Props) {
  useI18n();
  const expectedBlocks = comparison.expectedBlocks ?? [];
  const observedBlocks = comparison.observedBlocks ?? [];
  const observedById = new Map(
    observedBlocks.map((block) => [block.observedBlockId, block]),
  );
  const validRows = Array.from(
    new Set(
      expectedBlocks
        .map((block) => block.expectedRow)
        .filter((row): row is number => typeof row === "number" && row > 0),
    ),
  ).sort((a, b) => a - b);
  const unplacedExpected = expectedBlocks.filter(
    (block) => block.expectedRow == null || block.expectedRow < 1,
  );
  const unmatchedObserved = observedBlocks.filter(
    (block) => !block.matchedExpectedBlockId,
  );

  const blockCard = (block: ExpectedBlockResult) => {
    const observed = block.matchedObservedBlockId
      ? observedById.get(block.matchedObservedBlockId)
      : undefined;
    const selected = observed?.observedBlockId === selectedObservedBlockId;
    const sku = skuFor(block.productId);
    return (
      <button
        key={block.expectedBlockId}
        type="button"
        disabled={!observed}
        onClick={() =>
          observed &&
          onSelectObservedBlock(selected ? null : observed.observedBlockId)
        }
        className={`min-w-[190px] rounded-xl border p-3 text-left transition ${statusStyles[block.status] ?? statusStyles.UNAVAILABLE} ${selected ? "ring-2 ring-brand ring-offset-2" : ""} ${observed ? "cursor-pointer" : "cursor-default"}`}
      >
        <div className="flex items-start justify-between gap-2">
          <p className="font-semibold text-sm">
            {block.productName || productNameFor(block.productId)}
          </p>
          <StatusBadge status={block.status} />
        </div>
        {sku && (
          <p className="mt-1 text-[11px] opacity-75">
            {t("SKU: ")}
            {sku}
          </p>
        )}
        <p className="mt-3 text-xs">
          {t("Expected order ")}
          {value(block.expectedOrder)}
        </p>
        <p className="mt-1 text-xs">
          {t("Quantity: ")}
          {value(block.expectedQuantity)} {t("expected /")}{" "}
          {value(observed?.actualQuantity)} {t("observed")}
        </p>
        {observed && (
          <p className="mt-1 text-xs">
            {t("Observed row/order: ")}
            {value(observed.observedRow)} / {value(observed.observedOrder)}
          </p>
        )}
        {block.reason && (
          <p className="mt-2 text-[11px] opacity-80">{block.reason}</p>
        )}
      </button>
    );
  };

  return (
    <div className="space-y-6">
      <div className="lt-card p-6">
        <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
          <SectionLabel>{t("Expected Shelf Layout")}</SectionLabel>
          <p className="text-xs text-lt-muted">
            {t(
              "Rows and orders use the persisted 1-based comparator snapshot.",
            )}
          </p>
        </div>
        {!expectedBlocks.length ? (
          <p className="text-sm text-lt-muted">
            {t("No expected blocks were persisted for this inspection.")}
          </p>
        ) : (
          <div className="space-y-5">
            {validRows.map((row) => (
              <section
                key={row}
                aria-label={t("Expected shelf row {value0}", { value0: row })}
              >
                <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-lt-muted">
                  {t("Shelf row ")}
                  {row}
                </p>
                <div className="flex gap-3 overflow-x-auto pb-2">
                  {expectedBlocks
                    .filter((block) => block.expectedRow === row)
                    .sort(
                      (left, right) =>
                        (left.expectedOrder ?? Number.MAX_SAFE_INTEGER) -
                        (right.expectedOrder ?? Number.MAX_SAFE_INTEGER),
                    )
                    .map(blockCard)}
                </div>
              </section>
            ))}
            {!!unplacedExpected.length && (
              <section
                aria-label={t("Expected blocks with unavailable placement")}
              >
                <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-lt-muted">
                  {t("Placement unavailable")}
                </p>
                <div className="flex gap-3 overflow-x-auto pb-2">
                  {unplacedExpected.map(blockCard)}
                </div>
              </section>
            )}
          </div>
        )}
      </div>

      <div className="lt-card p-6">
        <SectionLabel className="mb-4">
          {t("Block Comparison Detail")}
        </SectionLabel>
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left text-lt-muted">
            <thead>
              <tr>
                {[
                  t("Expected block"),
                  "Product",
                  t("Expected row/order"),
                  t("Observed row/order"),
                  t("Expected qty"),
                  t("Observed qty"),
                  "Status",
                  "Explanation",
                ].map((title) => (
                  <th key={title} className="p-2 whitespace-nowrap">
                    {t(title)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {expectedBlocks.map((block) => {
                const observed = block.matchedObservedBlockId
                  ? observedById.get(block.matchedObservedBlockId)
                  : undefined;
                const sku = skuFor(block.productId);
                return (
                  <tr
                    key={block.expectedBlockId}
                    className="border-t border-lt-border align-top"
                  >
                    <td className="p-2 font-mono text-xs">
                      {block.expectedBlockId}
                    </td>
                    <td className="p-2 text-lt-text">
                      {block.productName || productNameFor(block.productId)}
                      {sku && (
                        <span className="block text-xs text-lt-muted">
                          {sku}
                        </span>
                      )}
                    </td>
                    <td className="p-2">
                      {value(block.expectedRow)} / {value(block.expectedOrder)}
                    </td>
                    <td className="p-2">
                      {value(observed?.observedRow)} /{" "}
                      {value(observed?.observedOrder)}
                    </td>
                    <td className="p-2">{value(block.expectedQuantity)}</td>
                    <td className="p-2">{value(observed?.actualQuantity)}</td>
                    <td className="p-2">
                      <StatusBadge status={block.status} />
                    </td>
                    <td className="p-2 min-w-[220px]">
                      {explanationFor(block, observed, comparison)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
        {!expectedBlocks.length && (
          <p className="text-sm text-lt-muted">
            {t("No expected block detail is available.")}
          </p>
        )}

        <div className="mt-6 border-t border-lt-border pt-5">
          <p className="text-sm font-semibold text-lt-text">
            {t("Unmatched observed blocks")}
          </p>
          <p className="mt-1 text-xs text-lt-muted">
            {t(
              "EXTRA and UNKNOWN observations remain visible even without a corresponding expected block.",
            )}
          </p>
          {!unmatchedObserved.length ? (
            <p className="mt-3 text-sm text-lt-muted">
              {t("No unmatched observed blocks.")}
            </p>
          ) : (
            <div className="mt-3 grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
              {unmatchedObserved.map((block) => {
                const selected =
                  selectedObservedBlockId === block.observedBlockId;
                return (
                  <button
                    key={block.observedBlockId}
                    type="button"
                    onClick={() =>
                      onSelectObservedBlock(
                        selected ? null : block.observedBlockId,
                      )
                    }
                    className={`rounded-xl border p-3 text-left ${statusStyles[block.status] ?? statusStyles.UNAVAILABLE} ${selected ? "ring-2 ring-brand ring-offset-2" : ""}`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <p className="font-semibold text-sm">
                        {productNameFor(block.productId)}
                      </p>
                      <StatusBadge status={block.status} />
                    </div>
                    <p className="mt-2 text-xs">
                      {t("Observed row/order: ")}
                      {value(block.observedRow)} / {value(block.observedOrder)}
                    </p>
                    <p className="mt-1 text-xs">
                      {t("Detected objects: ")}
                      {block.actualQuantity}
                    </p>
                    {block.reason && (
                      <p className="mt-2 text-[11px] opacity-80">
                        {block.reason}
                      </p>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
