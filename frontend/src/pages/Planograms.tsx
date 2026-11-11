import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import Pagination from "../components/ui/Pagination";
import ListTools from "../components/ui/ListTools";
import useListQuery from "../hooks/useListQuery";
import usePagedCollection from "../hooks/usePagedCollection";
import PlanogramCard from "../features/planograms/components/PlanogramCard";
import PageHeader from "../components/ui/PageHeader";
import Modal from "../components/ui/Modal";
import Field from "../components/ui/Field";
import { useFeedback } from "../components/feedback/feedbackContext";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { duplicatePlanogram, updatePlanogramStatus } from "../api/planograms";
import type { PlanogramResponse, PlanogramStatus } from "../api/planograms";
import { fetchStores } from "../api/stores";
import type { StoreResponse } from "../api/stores";
import { apiErrorMessage } from "../api/errors";
import { useAuth } from "../auth/authContext";
import { planogramEditorRoles } from "../api/auth";

const inputClass =
  "rounded-xl border border-lt-border bg-lt-elevated px-3 py-2.5 text-sm text-lt-text focus:outline-none focus:border-brand/40";

export default function Planograms() {
  useI18n();
  const { confirm, notify } = useFeedback();
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";
  const { query, update } = useListQuery();
  const {
    items: planograms,
    setItems: setPlanograms,
    data,
    loading,
    error: listError,
    reload,
  } = usePagedCollection<PlanogramResponse>("/planograms", query, (page) =>
    update({ page }),
  );
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const filters = {
    storeId: query.storeId || "",
    status: (query.status || "") as "" | PlanogramStatus,
    search: query.search || "",
  };
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [duplicate, setDuplicate] = useState<PlanogramResponse | null>(null);
  const [duplicateCode, setDuplicateCode] = useState("");
  const [duplicateName, setDuplicateName] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    fetchStores(controller.signal)
      .then(setStores)
      .catch(() => {});
    return () => controller.abort();
  }, []);
  const changeFilters = (patch: Partial<typeof filters>) => update(patch);

  const changeStatus = async (
    planogram: PlanogramResponse,
    status: PlanogramStatus,
  ) => {
    if (
      busyId ||
      !(await confirm({
        title: t("Update planogram status?"),
        description: t(
          "Change {value0} from {value1} to {value2}. This changes its availability for inspections.",
          {
            value0: planogram.code,
            value1: t(planogram.status),
            value2: t(status),
          },
        ),
        confirmLabel: t("Update status"),
      }))
    )
      return;
    setBusyId(planogram.planogramId);
    setError(null);
    try {
      const updated = await updatePlanogramStatus(
        planogram.planogramId,
        status,
      );
      setPlanograms((current) =>
        current
          .map((item) =>
            item.planogramId === updated.planogramId ? updated : item,
          )
          .filter((item) => !filters.status || item.status === filters.status),
      );
      reload();
      notify(
        t("{value0} is now {value1}.", {
          value0: planogram.code,
          value1: t(status),
        }),
      );
    } catch (err) {
      setError(apiErrorMessage(err, t("Failed to change Planogram status.")));
    } finally {
      setBusyId(null);
    }
  };

  const openDuplicate = (planogram: PlanogramResponse) => {
    setDuplicate(planogram);
    setDuplicateCode(`${planogram.code}-COPY`);
    setDuplicateName(`${planogram.name} Copy`);
    setError(null);
  };

  const submitDuplicate = async () => {
    if (!duplicate || busyId) return;
    if (!duplicateCode.trim() || !duplicateName.trim())
      return setError(t("New Code and Name are required."));
    setBusyId(duplicate.planogramId);
    setError(null);
    try {
      const created = await duplicatePlanogram(
        duplicate.planogramId,
        duplicateCode.trim(),
        duplicateName.trim(),
      );
      setDuplicate(null);
      navigate(`/planograms/${encodeURIComponent(created.planogramId)}/edit`);
    } catch (err) {
      setError(apiErrorMessage(err, t("Failed to duplicate Planogram.")));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="min-h-[60vh] bg-lt-bg ">
      <main className="pt-8 pb-20 px-5 max-w-6xl mx-auto">
        <PageHeader
          eyebrow={t("Shelf planning")}
          title={t("Planograms")}
          description={t(
            "Design shelf layouts and keep every store aligned with your plan.",
          )}
          actions={
            user &&
            planogramEditorRoles.includes(user.role) && (
              <Link
                to="/planograms/create"
                state={{ returnTo: location.pathname + location.search }}
                className="ui-link-button"
              >
                {t("Create planogram")}
              </Link>
            )
          }
        />
        <section className="planogram-filters grid gap-3 md:grid-cols-3">
          <select
            aria-label={t("Filter by Store")}
            className={inputClass}
            value={filters.storeId}
            onChange={(event) => changeFilters({ storeId: event.target.value })}
          >
            <option value="">{t("All Stores")}</option>
            {stores.map((store) => (
              <option key={store.storeId} value={store.storeId}>
                {store.storeName || store.storeCode || store.storeId}
              </option>
            ))}
          </select>
          <select
            aria-label={t("Filter by status")}
            className={inputClass}
            value={filters.status}
            onChange={(event) =>
              changeFilters({
                status: event.target.value as "" | PlanogramStatus,
              })
            }
          >
            <option value="">{t("All statuses")}</option>
            {(["DRAFT", "ACTIVE", "INACTIVE", "EXPIRED"] as const).map(
              (status) => (
                <option key={status} value={status}>
                  {t(status)}
                </option>
              ),
            )}
          </select>
        </section>
        {(error || listError) && (
          <Alert className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
            {error || listError}
          </Alert>
        )}
        <ListTools
          search={filters.search}
          onSearch={(search) => update({ search })}
          sort={query.sort || "newest"}
          onSort={(sort) => update({ sort })}
          placeholder={t("Search planograms…")}
        />
        {loading ? (
          <p role="status" className="text-center text-lt-muted mt-20">
            {t("Loading planograms...")}
          </p>
        ) : planograms.length === 0 ? (
          <div className="lt-card p-10 text-center text-lt-muted">
            {t("No Planograms match these filters.")}
          </div>
        ) : (
          <div className="planogram-collection">
            {planograms.map((planogram) => (
              <PlanogramCard
                key={planogram.planogramId}
                planogram={planogram}
                storeName={
                  stores.find((store) => store.storeId === planogram.storeId)
                    ?.storeName || planogram.storeId
                }
                isAdmin={isAdmin}
                canEdit={Boolean(
                  user && planogramEditorRoles.includes(user.role),
                )}
                busy={Boolean(busyId)}
                onDuplicate={() => openDuplicate(planogram)}
                onStatusChange={(target) =>
                  void changeStatus(planogram, target)
                }
              />
            ))}
          </div>
        )}
        <Pagination
          data={data}
          loading={loading}
          onPage={(page) => update({ page })}
          onSize={(size) => update({ size })}
        />
        {duplicate && (
          <Modal
            title={t("Duplicate {code}", { code: duplicate.code })}
            description={t(
              "Copy this layout and its SKU blocks into a new draft. Inspection history stays with the original.",
            )}
            busy={Boolean(busyId)}
            onClose={() => setDuplicate(null)}
            footer={
              <>
                <Button
                  type="button"
                  variant="secondary"
                  disabled={Boolean(busyId)}
                  onClick={() => setDuplicate(null)}
                >
                  {t("Cancel")}
                </Button>
                <Button
                  type="submit"
                  form="duplicate-planogram"
                  variant="primary"
                  loading={Boolean(busyId)}
                >
                  {t("Duplicate planogram")}
                </Button>
              </>
            }
          >
            {duplicate.products.some(
              (product) => product.isActive === false,
            ) && (
              <Alert tone="warning" className="mb-4">
                {t(
                  "This layout includes inactive products. Activate or replace them before activating the copy.",
                )}
              </Alert>
            )}
            <form
              id="duplicate-planogram"
              onSubmit={(event) => {
                event.preventDefault();
                void submitDuplicate();
              }}
              className="space-y-4"
            >
              {error && <Alert>{error}</Alert>}
              <Field
                label={t("New code")}
                required
                maxLength={100}
                value={duplicateCode}
                onChange={setDuplicateCode}
              />
              <Field
                label={t("New name")}
                required
                maxLength={255}
                value={duplicateName}
                onChange={setDuplicateName}
              />
            </form>
          </Modal>
        )}
      </main>
    </div>
  );
}
