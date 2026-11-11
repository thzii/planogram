import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import type React from "react";
import { MapPin, Pencil, RefreshCw, Save, X } from "lucide-react";
import type { StoreResponse } from "../../api/stores";
import type { StoreFormState } from "./storeForm";
import Alert from "../../components/ui/Alert";
import Button from "../../components/ui/Button";
import Field from "../../components/ui/Field";
import Switch from "../../components/ui/Switch";
import SectionLabel from "../../components/SectionLabel";

export function StoreDetail({
  store,
  error,
  onEdit,
}: {
  store: StoreResponse;
  error: string | null;
  onEdit: () => void;
}) {
  useI18n();
  return (
    <div>
      <div className="mb-6 flex items-start justify-between gap-3">
        <div>
          <SectionLabel className="mb-3">{t("Store Detail")}</SectionLabel>
          <h2 className="font-space text-2xl font-semibold text-lt-text">
            {store.storeName}
          </h2>
        </div>
        <StatusBadge active={store.isActive} />
      </div>
      {error && <Alert className="mb-4 text-sm text-red-600">{error}</Alert>}
      <dl className="space-y-4 text-sm">
        <Detail label={t("Store code")} value={store.storeCode} />
        <Detail label={t("Region")} value={store.region} />
        <Detail label={t("Address")} value={store.address} />
        <Detail
          label={t("GPS coordinates")}
          value={
            store.gpsLat === null || store.gpsLong === null
              ? null
              : `${store.gpsLat}, ${store.gpsLong}`
          }
        />
        <Detail label={t("Owner")} value={store.ownerName} />
        <Detail label={t("Owner phone")} value={store.ownerPhone} />
      </dl>
      <div
        className={`mt-6 rounded-xl border px-4 py-3 text-xs ${store.isActive ? "border-green-200 bg-green-50 text-green-700" : "border-amber-200 bg-amber-50 text-amber-800"}`}
      >
        {store.isActive
          ? t("This store is available in Planogram Builder and Inspection.")
          : t(
              "This store is inactive and hidden from new Planogram and Inspection selections.",
            )}
      </div>
      <Button
        type="button"
        onClick={onEdit}
        className="mt-6 inline-flex w-full items-center justify-center gap-2 rounded-full border border-lt-border bg-lt-surface px-5 py-3 text-sm font-medium text-lt-text transition hover:border-brand/40"
      >
        <Pencil className="h-4 w-4" /> {t("Edit Store")}
      </Button>
    </div>
  );
}

export function StoreForm({
  form,
  editing,
  saving,
  error,
  onChange,
  onCancel,
  onSubmit,
}: {
  form: StoreFormState;
  editing: boolean;
  saving: boolean;
  error: string | null;
  onChange: (value: StoreFormState) => void;
  onCancel: () => void;
  onSubmit: (event: React.FormEvent) => void;
}) {
  useI18n();
  const field = (key: keyof StoreFormState, value: string | boolean) =>
    onChange({ ...form, [key]: value });
  return (
    <form onSubmit={onSubmit}>
      <div className="mb-5 flex items-center justify-between">
        <div>
          <SectionLabel className="mb-2">
            {editing ? t("Edit Store") : t("New Store")}
          </SectionLabel>
          <h2 className="font-space text-2xl font-semibold text-lt-text">
            {editing ? t("Update details") : t("Create store")}
          </h2>
        </div>
        <Button
          aria-label={t("Close form")}
          type="button"
          onClick={onCancel}
          className="rounded-full p-2 text-lt-muted hover:bg-lt-elevated"
        >
          <X className="h-5 w-5" />
        </Button>
      </div>
      {error && (
        <Alert className="mb-4 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </Alert>
      )}
      <div className="space-y-4">
        <Field
          required
          label={t("Store name")}
          value={form.storeName}
          maxLength={255}
          onChange={(value) => field("storeName", value)}
        />
        <Field
          label={t("Store Code")}
          value={form.storeCode}
          maxLength={100}
          onChange={(value) => field("storeCode", value)}
          placeholder={t("Unique within your organization")}
        />
        <Field
          label={t("Address")}
          value={form.address}
          maxLength={500}
          onChange={(value) => field("address", value)}
        />
        <Field
          label={t("Region")}
          value={form.region}
          maxLength={150}
          onChange={(value) => field("region", value)}
        />
        <div className="grid grid-cols-2 gap-3">
          <Field
            label={t("Latitude")}
            type="number"
            step="any"
            value={form.gpsLat}
            onChange={(value) => field("gpsLat", value)}
            placeholder={t("-90 to 90")}
          />
          <Field
            label={t("Longitude")}
            type="number"
            step="any"
            value={form.gpsLong}
            onChange={(value) => field("gpsLong", value)}
            placeholder={t("-180 to 180")}
          />
        </div>
        <Field
          label={t("Owner Name")}
          value={form.ownerName}
          maxLength={150}
          onChange={(value) => field("ownerName", value)}
        />
        <Field
          label={t("Owner Phone")}
          value={form.ownerPhone}
          maxLength={30}
          onChange={(value) => field("ownerPhone", value)}
        />
        <Switch
          label={t("Active store")}
          description={t(
            "Inactive stores are retained but unavailable for new operations.",
          )}
          checked={form.isActive}
          disabled={saving}
          onChange={(checked) => field("isActive", checked)}
        />
      </div>
      <div className="mt-6 flex gap-3">
        <Button
          type="button"
          onClick={onCancel}
          disabled={saving}
          className="flex-1 rounded-full border border-lt-border px-4 py-3 text-sm font-medium text-lt-muted disabled:opacity-50"
        >
          <RefreshCw className="mr-2 inline h-4 w-4" />
          {t("Cancel")}
        </Button>
        <Button
          type="submit"
          disabled={saving}
          className="flex-1 rounded-full bg-brand px-4 py-3 text-sm font-medium text-white disabled:opacity-50"
        >
          <Save className="mr-2 inline h-4 w-4" />
          {saving ? t("Saving...") : t("Save Store")}
        </Button>
      </div>
    </form>
  );
}

function Detail({ label, value }: { label: string; value: string | null }) {
  useI18n();
  return (
    <div>
      <dt className="text-xs text-lt-dim">{t(label)}</dt>
      <dd className="mt-1 flex items-start gap-2 font-medium text-lt-text">
        {label === t("Address") && (
          <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-lt-muted" />
        )}
        {value || t("Not provided")}
      </dd>
    </div>
  );
}

export function StatusBadge({ active }: { active: boolean | null }) {
  useI18n();
  const label = active === null ? "UNKNOWN" : active ? "ACTIVE" : "INACTIVE";
  return (
    <span
      className={`rounded-full px-2.5 py-1 text-[9px] font-semibold tracking-wider ${active ? "bg-green-100 text-green-700" : "bg-lt-elevated text-lt-muted"}`}
    >
      {t(label)}
    </span>
  );
}
