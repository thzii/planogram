import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import Pagination from "../components/ui/Pagination";
import ListTools from "../components/ui/ListTools";
import useListQuery from "../hooks/useListQuery";
import usePagedCollection from "../hooks/usePagedCollection";
import PageHeader from "../components/ui/PageHeader";
import {
  StoreDetail,
  StoreForm,
  StatusBadge,
} from "../features/stores/StorePanels";
import {
  emptyForm,
  toForm,
  toRequest,
  validate,
  storeSaveErrorMessage,
  type StoreFormState,
} from "../features/stores/storeForm";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import React, { useState } from "react";
import { Building2, Plus } from "lucide-react";
import { createStore, fetchStore, updateStore } from "../api/stores";
import type { StoreResponse } from "../api/stores";
import { apiErrorMessage } from "../api/errors";

type StatusFilter = "ALL" | "ACTIVE" | "INACTIVE";

const Stores: React.FC = () => {
  useI18n();
  const { query, update } = useListQuery();
  const {
    items: stores,
    setItems: setStores,
    data,
    loading,
    error: listError,
    reload,
  } = usePagedCollection<StoreResponse>("/stores", query, (page) =>
    update({ page }),
  );
  const search = query.search || "";
  const statusFilter: StatusFilter = (query.status || "ALL") as StatusFilter;
  const setSearch = (search: string) => update({ search });
  const setStatusFilter = (status: StatusFilter) =>
    update({ status: status === "ALL" ? "" : status });
  const [selected, setSelected] = useState<StoreResponse | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [detailError, setDetailError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [form, setForm] = useState<StoreFormState | null>(null);
  const [editingId, setEditingId] = useState<string | null>(null);

  const loadStores = async () => reload();
  const filteredStores = stores;

  const selectStore = async (store: StoreResponse) => {
    setSelected(store);
    setDetailError(null);
    setDetailLoading(true);
    try {
      setSelected(await fetchStore(store.storeId));
    } catch (loadError) {
      setDetailError(
        apiErrorMessage(loadError, t("Failed to load store details.")),
      );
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
      setStores((current) =>
        editingId
          ? current.map((store) =>
              store.storeId === saved.storeId ? saved : store,
            )
          : [...current, saved],
      );
      reload();
      setSelected(saved);
      setForm(null);
      setEditingId(null);
      setSuccess(
        editingId
          ? t("Store updated successfully.")
          : t("Store created successfully."),
      );
    } catch (saveError) {
      setDetailError(
        storeSaveErrorMessage(saveError, editingId ? "update" : "create"),
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="page-stores min-h-[60vh] bg-lt-bg ">
      <main className="mx-auto max-w-7xl px-5 pb-20 pt-8">
        <PageHeader
          eyebrow={t("Store management")}
          title={t("Your stores")}
          description={t(
            "Manage locations, store details and availability for inspections.",
          )}
          actions={
            <Button type="button" variant="primary" onClick={openCreate}>
              <Plus className="h-4 w-4" />
              {t("Add store")}
            </Button>
          }
        />

        <ListTools
          search={search}
          onSearch={setSearch}
          sort={query.sort || "newest"}
          onSort={(sort) => update({ sort })}
          placeholder={t("Search stores…")}
        />
        {success && (
          <Alert
            tone="success"
            className="mb-6 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700"
          >
            {success}
          </Alert>
        )}
        {listError && (
          <Alert className="mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
            {listError}
            <Button
              type="button"
              onClick={() => void loadStores()}
              className="ml-3 font-medium underline"
            >
              {t("Retry")}
            </Button>
          </Alert>
        )}

        <div className="mb-7 flex flex-col gap-3 sm:flex-row">
          <div className="flex gap-2">
            {(["ALL", "ACTIVE", "INACTIVE"] as const).map((status) => (
              <Button
                key={status}
                type="button"
                onClick={() => setStatusFilter(status)}
                className={`rounded-full px-4 py-2 text-xs font-medium transition ${statusFilter === status ? "bg-brand text-white" : "border border-lt-border bg-lt-surface text-lt-muted hover:text-lt-text"}`}
              >
                {t(status)}
              </Button>
            ))}
          </div>
        </div>

        <div className="grid gap-6 lg:grid-cols-[minmax(0,1.4fr)_minmax(300px,0.8fr)]">
          <section aria-label={t("Store list")}>
            {loading && (
              <div
                role="status"
                className="lt-card p-12 text-center text-lt-muted"
              >
                {t("Loading stores...")}
              </div>
            )}
            {!loading && !listError && filteredStores.length === 0 && (
              <div className="lt-card p-12 text-center">
                <Building2 className="mx-auto mb-3 h-8 w-8 text-lt-dim" />
                <p className="font-medium text-lt-text">
                  {t("No stores found.")}
                </p>
                <p className="mt-2 text-sm text-lt-muted">
                  {t("Create a store or adjust the filters.")}
                </p>
              </div>
            )}
            {!loading && (
              <div className="store-directory">
                {filteredStores.map((store) => (
                  <Button
                    type="button"
                    key={store.storeId}
                    onClick={() => void selectStore(store)}
                    className={`store-directory-row ${selected?.storeId === store.storeId ? "border-brand/50 ring-2 ring-brand/10" : "lt-card-link"}`}
                  >
                    <div className="mb-3 flex items-start justify-between gap-3">
                      <span className="rounded-lg bg-lt-elevated p-2 text-lt-muted">
                        <Building2 className="h-4 w-4" />
                      </span>
                      <StatusBadge active={store.isActive} />
                    </div>
                    <h2 className="font-space text-lg font-semibold text-lt-text">
                      {store.storeName}
                    </h2>
                    <p className="mt-1 font-mono text-xs text-lt-muted">
                      {store.storeCode || t("No store code")}
                    </p>
                    <p className="mt-3 line-clamp-2 text-sm text-lt-muted">
                      {store.region ||
                        store.address ||
                        t("No location details")}
                    </p>
                  </Button>
                ))}
              </div>
            )}
          </section>

          <aside className="store-detail-panel lg:sticky lg:top-24">
            {detailLoading ? (
              <p role="status" className="py-8 text-center text-lt-muted">
                {t("Loading store details...")}
              </p>
            ) : form ? (
              <StoreForm
                form={form}
                editing={Boolean(editingId)}
                saving={saving}
                error={detailError}
                onChange={setForm}
                onCancel={() => {
                  setForm(null);
                  setEditingId(null);
                  setDetailError(null);
                }}
                onSubmit={submit}
              />
            ) : selected ? (
              <StoreDetail
                store={selected}
                error={detailError}
                onEdit={openEdit}
              />
            ) : (
              <div className="py-8 text-center">
                <Building2 className="mx-auto mb-3 h-8 w-8 text-lt-dim" />
                <p className="text-lt-muted">
                  {t("Select a store to view details.")}
                </p>
              </div>
            )}
          </aside>
        </div>
        <Pagination
          data={data}
          loading={loading}
          onPage={(page) => update({ page })}
          onSize={(size) => update({ size })}
        />
      </main>
    </div>
  );
};

export default Stores;
