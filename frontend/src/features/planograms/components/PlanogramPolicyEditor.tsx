import { t } from "../../../i18n/core";
import type usePlanogramEditor from "../hooks/usePlanogramEditor";

const inputClass =
  "w-full min-w-0 max-w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text focus:outline-none focus:border-brand/40 focus:ring-2 focus:ring-brand/10";

type Props = Pick<
  ReturnType<typeof usePlanogramEditor> & { editing: boolean },
  "products" | "policy" | "setPolicy"
>;
export default function PlanogramPolicyEditor({
  products,
  policy,
  setPolicy,
}: Props) {
  return (
    <section className="lt-card p-6 sm:p-8 space-y-4">
      <h2 className="text-xl font-medium">{t("Audit policy")}</h2>

      <label className="block text-sm space-y-2">
        {t("Facing requirement")}
        <select
          className={inputClass}
          value={policy.facingMode}
          onChange={(e) =>
            setPolicy({
              ...policy,
              facingMode: e.target.value as "EXACT" | "MINIMUM",
            })
          }
        >
          <option value="EXACT">
            {t("Exact count — excess facings fail")}
          </option>
          <option value="MINIMUM">
            {t("Minimum count — additional facings in the block are allowed")}
          </option>
        </select>
      </label>
      <label className="block text-sm space-y-2">
        {t("Allowed extras")}
        <select
          multiple
          className={inputClass}
          value={policy.allowedProductIds}
          onChange={(e) =>
            setPolicy({
              ...policy,
              allowedProductIds: Array.from(
                e.target.selectedOptions,
                (o) => o.value,
              ),
            })
          }
        >
          {products.map((p) => (
            <option key={p.productId} value={p.productId}>
              {p.productName} ({p.skuCode})
            </option>
          ))}
        </select>
      </label>
    </section>
  );
}
