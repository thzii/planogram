import { RefreshCw } from "lucide-react";
import React, { useEffect, useMemo, useState } from "react";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { apiErrorMessage, inspectionFailureMessage } from "../api/errors";
import {
  fetchInspectionHistory,
  type InspectionHistoryPage,
  type InspectionStatus,
} from "../api/inspections";
import { fetchPlanograms, type PlanogramResponse } from "../api/planograms";
import { fetchStores, type StoreResponse } from "../api/stores";
import Button from "../components/ui/Button";
import Field from "../components/ui/Field";
import PageHeader from "../components/ui/PageHeader";
import Pagination from "../components/ui/Pagination";
import AuditDecisionBadge from "../features/inspections/components/AuditDecisionBadge";
import { getLocale, t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";

const statuses: InspectionStatus[] = [
  "PENDING",
  "PROCESSING",
  "COMPLETED",
  "FAILED",
];
const statusStyle: Record<InspectionStatus, string> = {
  PENDING: "bg-amber-50 text-amber-700 border-amber-200",
  PROCESSING: "bg-blue-50 text-blue-700 border-blue-200",
  COMPLETED: "bg-emerald-50 text-emerald-700 border-emerald-200",
  FAILED: "bg-red-50 text-red-700 border-red-200",
};

const dateInstant = (date: string, endOfDay: boolean) => {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return undefined;
  const value = new Date(`${date}T${endOfDay ? "23:59:59.999" : "00:00:00"}`);
  return Number.isNaN(value.getTime()) ? undefined : value.toISOString();
};
const startInstant = (date: string) => dateInstant(date, false);
const endInstant = (date: string) => dateInstant(date, true);
const formatDate = (value: string | null) =>
  value
    ? new Intl.DateTimeFormat(getLocale(), {
        dateStyle: "medium",
        timeStyle: "short",
      }).format(new Date(value))
    : t("Time unavailable");

const History: React.FC = () => {
  const { language } = useI18n();
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const queryKey = searchParams.toString();
  const requestedSize = Number(searchParams.get("size") || 20);
  const pageSize = [10, 20, 50].includes(requestedSize) ? requestedSize : 20;
  const page = Math.max(
    0,
    Number.parseInt(searchParams.get("page") || "0", 10) || 0,
  );
  const appliedFilters = {
    storeId: searchParams.get("storeId") || "",
    planogramId: searchParams.get("planogramId") || "",
    status: searchParams.get("status") || "",
    from: searchParams.get("from") || "",
    to: searchParams.get("to") || "",
  };
  const [filterDraft, setFilterDraft] = useState({
    queryKey,
    values: appliedFilters,
  });
  const filters =
    filterDraft.queryKey === queryKey ? filterDraft.values : appliedFilters;
  const setFilters = (next: React.SetStateAction<typeof appliedFilters>) => {
    setFilterDraft({
      queryKey,
      values: typeof next === "function" ? next(filters) : next,
    });
  };
  const [history, setHistory] = useState<InspectionHistoryPage | null>(null);
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [planograms, setPlanograms] = useState<PlanogramResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.allSettled([
      fetchStores(controller.signal),
      fetchPlanograms(controller.signal),
    ]).then(([storeResult, planogramResult]) => {
      if (storeResult.status === "fulfilled") setStores(storeResult.value);
      if (planogramResult.status === "fulfilled")
        setPlanograms(planogramResult.value);
    });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    const params = new URLSearchParams(queryKey);
    queueMicrotask(() => {
      if (!controller.signal.aborted) {
        setLoading(true);
        setError(null);
      }
    });
    fetchInspectionHistory(
      {
        page,
        size: pageSize,
        storeId: params.get("storeId") || undefined,
        planogramId: params.get("planogramId") || undefined,
        status: (params.get("status") || undefined) as
          | InspectionStatus
          | undefined,
        createdFrom: startInstant(params.get("from") || ""),
        createdTo: endInstant(params.get("to") || ""),
      },
      controller.signal,
    )
      .then((result) => {
        if (controller.signal.aborted) return;
        const lastPage = Math.max(0, result.totalPages - 1);
        if (page > lastPage) {
          const corrected = new URLSearchParams(queryKey);
          corrected.set("page", String(lastPage));
          setSearchParams(corrected, { replace: true });
          return;
        }
        setHistory(result);
      })
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(
              requestError,
              t("Inspection history could not be loaded."),
            ),
          );
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [page, pageSize, queryKey, reloadKey, language, setSearchParams]);

  const visiblePlanograms = useMemo(
    () =>
      filters.storeId
        ? planograms.filter(
            (planogram) => planogram.storeId === filters.storeId,
          )
        : planograms,
    [filters.storeId, planograms],
  );

  const applyFilters = (event: React.FormEvent) => {
    event.preventDefault();
    setLoading(true);
    const next = new URLSearchParams();
    if (filters.storeId) next.set("storeId", filters.storeId);
    if (filters.planogramId) next.set("planogramId", filters.planogramId);
    if (filters.status) next.set("status", filters.status);
    if (filters.from) next.set("from", filters.from);
    if (filters.to) next.set("to", filters.to);
    next.set("page", "0");
    next.set("size", String(pageSize));
    if (next.toString() === queryKey) setReloadKey((value) => value + 1);
    else setSearchParams(next);
  };

  const changePage = (nextPage: number) => {
    setLoading(true);
    const next = new URLSearchParams(searchParams);
    next.set("page", String(nextPage));
    setSearchParams(next);
  };

  return (
    <div className="page-history min-h-[60vh] bg-lt-bg ">
      <main className="pt-8 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          <PageHeader
            title={t("Inspection history")}
            actions={
              <Button
                type="button"
                variant="secondary"
                onClick={() => setReloadKey((value) => value + 1)}
                disabled={loading}
              >
                <RefreshCw
                  className={`h-4 w-4 ${loading ? "animate-spin" : ""}`}
                />
                {t("Refresh")}
              </Button>
            }
          />

          <form
            onSubmit={applyFilters}
            className="filter-form lt-card mb-7 grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-5"
          >
            <label className="text-xs font-medium text-lt-muted">
              {t("Store")}
              <select
                value={filters.storeId}
                onChange={(event) =>
                  setFilters((current) => ({
                    ...current,
                    storeId: event.target.value,
                    planogramId: "",
                  }))
                }
                className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text"
              >
                <option value="">{t("All accessible stores")}</option>
                {stores.map((store) => (
                  <option key={store.storeId} value={store.storeId}>
                    {store.storeName || store.storeCode || store.storeId}
                  </option>
                ))}
              </select>
            </label>
            <label className="text-xs font-medium text-lt-muted">
              {t("Planogram")}
              <select
                value={filters.planogramId}
                onChange={(event) =>
                  setFilters((current) => ({
                    ...current,
                    planogramId: event.target.value,
                  }))
                }
                className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text"
              >
                <option value="">{t("All planograms")}</option>
                {visiblePlanograms.map((planogram) => (
                  <option
                    key={planogram.planogramId}
                    value={planogram.planogramId}
                  >
                    {planogram.name || planogram.code}
                  </option>
                ))}
              </select>
            </label>
            <label className="text-xs font-medium text-lt-muted">
              {t("Status")}
              <select
                value={filters.status}
                onChange={(event) =>
                  setFilters((current) => ({
                    ...current,
                    status: event.target.value,
                  }))
                }
                className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text"
              >
                <option value="">{t("All statuses")}</option>
                {statuses.map((status) => (
                  <option key={status} value={status}>
                    {t(status)}
                  </option>
                ))}
              </select>
            </label>
            <Field
              label={t("From")}
              type="date"
              value={filters.from}
              max={filters.to || undefined}
              onChange={(value) =>
                setFilters((current) => ({ ...current, from: value }))
              }
            />
            <Field
              label={t("To")}
              type="date"
              value={filters.to}
              min={filters.from || undefined}
              onChange={(value) =>
                setFilters((current) => ({ ...current, to: value }))
              }
            />
            <div className="flex gap-2 sm:col-span-2 lg:col-span-5">
              <Button
                type="submit"
                className="rounded-full bg-brand px-5 py-2.5 text-sm font-medium text-white hover:bg-brand-hover"
              >
                {t("Apply filters")}
              </Button>
              <Button
                type="button"
                onClick={() => {
                  setFilters({
                    storeId: "",
                    planogramId: "",
                    status: "",
                    from: "",
                    to: "",
                  });
                  setSearchParams({ page: "0" });
                }}
                className="rounded-full border border-lt-border px-5 py-2.5 text-sm font-medium text-lt-muted hover:text-lt-text"
              >
                {t("Clear")}
              </Button>
            </div>
          </form>

          {loading && (
            <div
              className="lt-card p-12 text-center text-lt-muted"
              role="status"
            >
              {t("Loading inspection history...")}
            </div>
          )}
          {!loading && error && (
            <div
              className="lt-card border-red-200 p-8 text-center"
              role="alert"
            >
              <p className="text-red-700">{error}</p>
              <Button
                type="button"
                onClick={() => setReloadKey((value) => value + 1)}
                className="mt-4 text-sm font-medium text-brand"
              >
                {t("Try again")}
              </Button>
            </div>
          )}
          {!loading && !error && history?.content.length === 0 && (
            <div className="lt-card p-12 text-center">
              <p className="font-medium text-lt-text">
                {t("No inspections found.")}
              </p>
            </div>
          )}
          {!loading && !error && history && history.content.length > 0 && (
            <>
              <div className="space-y-3">
                {history.content.map((inspection) => {
                  const zone = inspection.zoneName || inspection.zoneCode;
                  const isFacingScore = [
                    "planogram-compliance-v3",
                    "planogram-audit-v4",
                  ].includes(inspection.complianceModelVersion ?? "");
                  const complianceScore = isFacingScore
                    ? inspection.planogramComplianceScore
                    : inspection.blockComplianceScore;
                  return (
                    <Link
                      state={{ returnTo: location.pathname + location.search }}
                      key={inspection.sessionId}
                      to={`/results/${encodeURIComponent(inspection.sessionId)}`}
                      className="lt-card lt-card-link block p-5 sm:p-6"
                    >
                      <div className="flex flex-col gap-5 sm:flex-row sm:items-start sm:justify-between">
                        <div className="min-w-0 flex-1">
                          <div className="mb-2 flex flex-wrap items-center gap-2">
                            <h2 className="truncate text-lg font-medium text-lt-text">
                              {inspection.planogramName ||
                                inspection.planogramId ||
                                t("Planogram metadata unavailable")}
                            </h2>
                            <span
                              className={`rounded-full border px-2.5 py-1 text-[11px] font-semibold ${statusStyle[inspection.status]}`}
                            >
                              {t(inspection.status)}
                            </span>
                          </div>
                          <p className="text-sm text-lt-muted">
                            {inspection.storeName ||
                              inspection.storeId ||
                              t("Store metadata unavailable")}
                            {zone ? ` · ${zone}` : ""}
                          </p>
                          <p className="mt-2 text-xs text-lt-dim">
                            {formatDate(inspection.createdAt)}
                          </p>
                          {inspection.status === "FAILED" &&
                            inspection.failureReason && (
                              <p className="mt-3 text-sm text-red-700">
                                {inspectionFailureMessage(
                                  inspection.failureReason,
                                )}
                              </p>
                            )}
                        </div>
                        <div className="flex shrink-0 flex-wrap gap-6 sm:text-right">
                          <AuditDecisionBadge
                            decision={inspection.decision}
                            reviewRequired={inspection.reviewRequired}
                          />
                          <div>
                            <p className="text-2xl font-semibold tabular-nums text-lt-text">
                              {complianceScore == null
                                ? "—"
                                : `${Math.round(complianceScore)}%`}
                            </p>
                            <p className="mt-1 text-xs text-lt-dim">
                              {t(
                                isFacingScore
                                  ? "Planogram compliance"
                                  : "Block compliance",
                              )}
                            </p>
                          </div>
                          {inspection.quantityScore != null && (
                            <div>
                              <p className="text-2xl font-semibold tabular-nums text-lt-text">
                                {Math.round(inspection.quantityScore)}%
                              </p>
                              <p className="mt-1 text-xs text-lt-dim">
                                {t("Quantity KPI")}
                              </p>
                            </div>
                          )}
                        </div>
                      </div>
                    </Link>
                  );
                })}
              </div>
            </>
          )}
          <Pagination
            data={history}
            loading={loading}
            onPage={changePage}
            onSize={(size) => {
              const next = new URLSearchParams(searchParams);
              next.set("size", String(size));
              next.set("page", "0");
              setSearchParams(next);
            }}
          />
        </div>
      </main>
    </div>
  );
};

export default History;
