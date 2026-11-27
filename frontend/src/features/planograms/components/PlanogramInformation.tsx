import Field from "../../../components/ui/Field";
import { t } from "../../../i18n/core";
import type usePlanogramEditor from "../hooks/usePlanogramEditor";

const inputClass =
  "w-full min-w-0 max-w-full rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-lt-text focus:outline-none focus:border-brand/40 focus:ring-2 focus:ring-brand/10";

type Props = Pick<
  ReturnType<typeof usePlanogramEditor> & { editing: boolean },
  "stores" | "info" | "setInfo" | "status"
>;
export default function PlanogramInformation({
  stores,
  info,
  setInfo,
  status,
}: Props) {
  return (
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
            {t("Use lifecycle actions on the Planogram list to change status.")}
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
  );
}
