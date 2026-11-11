import Field from "../components/ui/Field";
import { getLocale } from "../i18n/core";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import StatCard from "../components/ui/StatCard";
import PageHeader from "../components/ui/PageHeader";
import {
  InspectionTrendChart,
  ComplianceTrendChart,
} from "../features/overview/components/TrendCharts";
import Button from "../components/ui/Button";
import React, { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { RefreshCw } from "lucide-react";
import SectionLabel from "../components/SectionLabel";
import { operationalRoles } from "../api/auth";
import {
  fetchDashboardOverview,
  type DashboardOverviewResponse,
} from "../api/dashboard";
import { apiErrorMessage } from "../api/errors";
import { fetchStores, type StoreResponse } from "../api/stores";
import { useAuth } from "../auth/authContext";

const statusStyles: Record<string, string> = {
  PENDING: "border-amber-200 bg-amber-50 text-amber-700",
  PROCESSING: "border-blue-200 bg-blue-50 text-blue-700",
  COMPLETED: "border-emerald-200 bg-emerald-50 text-emerald-700",
  FAILED: "border-red-200 bg-red-50 text-red-700",
};

const localDate = (date: Date) => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
};

const defaultDateRange = () => {
  const to = new Date();
  const from = new Date(to);
  from.setDate(from.getDate() - 29);
  return { from: localDate(from), to: localDate(to) };
};

const dateInstant = (date: string, endOfDay: boolean) =>
  new Date(`${date}T${endOfDay ? "23:59:59.999" : "00:00:00"}`).toISOString();

const formatDateTime = (value: string | null) =>
  value
    ? new Intl.DateTimeFormat(getLocale(), {
        dateStyle: "medium",
        timeStyle: "short",
      }).format(new Date(value))
    : t("Time unavailable");

const Overview: React.FC = () => {
  useI18n();
  const { user } = useAuth();
  const canOperate = Boolean(user && operationalRoles.includes(user.role));
  const defaults = useMemo(() => defaultDateRange(), []);
  const [searchParams, setSearchParams] = useSearchParams();
  const queryKey = searchParams.toString();
  const [filters, setFilters] = useState({
    storeId: searchParams.get("storeId") || "",
    from: searchParams.get("from") || defaults.from,
    to: searchParams.get("to") || defaults.to,
  });
  const [dashboard, setDashboard] = useState<DashboardOverviewResponse | null>(
    null,
  );
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [loading, setLoading] = useState(canOperate);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!canOperate) return;
    const controller = new AbortController();
    fetchStores(controller.signal)
      .then(setStores)
      .catch(() => undefined);
    return () => controller.abort();
  }, [canOperate]);

  useEffect(() => {
    if (!canOperate) return;
    const controller = new AbortController();
    const params = new URLSearchParams(queryKey);
    const from = params.get("from") || defaults.from;
    const to = params.get("to") || defaults.to;
    queueMicrotask(() => {
      if (!controller.signal.aborted) {
        setLoading(true);
        setError(null);
      }
    });
    fetchDashboardOverview(
      {
        createdFrom: dateInstant(from, false),
        createdTo: dateInstant(to, true),
        storeId: params.get("storeId") || undefined,
        timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
      },
      controller.signal,
    )
      .then(setDashboard)
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(
              requestError,
              t("Dashboard data could not be loaded."),
            ),
          );
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [canOperate, defaults.from, defaults.to, queryKey, reloadKey]);

  const applyFilters = (event: React.FormEvent) => {
    event.preventDefault();
    const next = new URLSearchParams();
    if (filters.storeId) next.set("storeId", filters.storeId);
    next.set("from", filters.from);
    next.set("to", filters.to);
    setSearchParams(next);
  };

  const metrics = dashboard
    ? [
        {
          label: t("Total inspections"),
          value: String(dashboard.totalInspections),
        },
        {
          label: t("Completed"),
          value: String(dashboard.completedInspections),
        },
        { label: t("Pending"), value: String(dashboard.pendingInspections) },
        {
          label: t("Processing"),
          value: String(dashboard.processingInspections),
        },
        { label: t("Failed"), value: String(dashboard.failedInspections) },
        {
          label: t("Avg. block compliance"),
          value:
            dashboard.averageBlockComplianceScore === null
              ? t("No data")
              : `${dashboard.averageBlockComplianceScore.toFixed(1)}%`,
          accent: true,
        },
      ]
    : [];

  return (
    <div className="min-h-[60vh] bg-lt-bg ">
      <main className="px-5 pb-20 pt-8">
        <div className="mx-auto max-w-6xl">
          <PageHeader
            eyebrow={t("Operational analytics")}
            title={t("Store overview")}
            description={t(
              "Track inspections, shelf compliance and recent activity across your stores.",
            )}
            actions={
              canOperate && (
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
              )
            }
          />

          {!canOperate && (
            <div className="lt-card p-8 text-sm text-lt-muted">
              {t(
                "Dashboard analytics are available to operational roles with authorized Store access.",
              )}
            </div>
          )}

          {canOperate && (
            <>
              <form
                onSubmit={applyFilters}
                className="overview-filters filter-form"
              >
                <label className="overview-store-field text-xs font-medium text-lt-muted">
                  {t("Store")}
                  <select
                    value={filters.storeId}
                    onChange={(event) =>
                      setFilters((current) => ({
                        ...current,
                        storeId: event.target.value,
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
                <Field
                  label={t("From")}
                  type="date"
                  required
                  value={filters.from}
                  max={filters.to || undefined}
                  onChange={(value) =>
                    setFilters((current) => ({ ...current, from: value }))
                  }
                />
                <Field
                  label={t("To")}
                  type="date"
                  required
                  value={filters.to}
                  min={filters.from || undefined}
                  onChange={(value) =>
                    setFilters((current) => ({ ...current, to: value }))
                  }
                />
                <div className="overview-filter-action">
                  <Button
                    type="submit"
                    disabled={loading}
                    variant="primary"
                    className="w-full"
                  >
                    {t("Apply filters")}
                  </Button>
                </div>
              </form>

              {loading && (
                <div
                  className="lt-card p-14 text-center text-lt-muted"
                  role="status"
                >
                  {t("Loading dashboard analytics...")}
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

              {!loading && !error && dashboard && (
                <>
                  <div className="overview-metrics metric-ribbon">
                    {metrics.map((metric) => (
                      <StatCard
                        key={metric.label}
                        label={metric.label}
                        value={metric.value}
                        accent={metric.accent}
                      />
                    ))}
                  </div>
                  <p className="mb-9 text-xs text-lt-dim">
                    {t("Average Block Compliance uses")}{" "}
                    {dashboard.eligibleBlockComplianceSessions}{" "}
                    {t("completed block-compliance-v2 session")}
                    {dashboard.eligibleBlockComplianceSessions === 1
                      ? ""
                      : t("s")}{" "}
                    {t(
                      "with an available raw score. Sessions without a valid score are excluded.",
                    )}
                  </p>

                  <div className="overview-charts grid gap-8 lg:grid-cols-2">
                    <section className="lt-card p-6">
                      <SectionLabel className="mb-5">
                        {t("Inspections by creation day")}
                      </SectionLabel>
                      <InspectionTrendChart data={dashboard.inspectionTrend} />
                    </section>
                    <section className="lt-card p-6">
                      <SectionLabel className="mb-5">
                        {t("Block Compliance trend (%)")}
                      </SectionLabel>
                      <ComplianceTrendChart data={dashboard.complianceTrend} />
                    </section>
                  </div>

                  <div className="grid gap-7 lg:grid-cols-[2fr_1fr]">
                    <section>
                      <div className="mb-5 flex items-center justify-between">
                        <SectionLabel>{t("Recent inspections")}</SectionLabel>
                        <Link
                          to="/history"
                          className="text-sm font-medium text-lt-muted hover:text-lt-text"
                        >
                          {t("View all →")}
                        </Link>
                      </div>
                      {dashboard.recentInspections.length === 0 ? (
                        <div className="lt-card p-10 text-center text-sm text-lt-muted">
                          {t("No inspections match these filters.")}
                        </div>
                      ) : (
                        <div className="space-y-3">
                          {dashboard.recentInspections.map((inspection) => (
                            <Link
                              key={inspection.sessionId}
                              to={`/results/${encodeURIComponent(inspection.sessionId)}`}
                              className="lt-card lt-card-link block p-5"
                            >
                              <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                                <div>
                                  <div className="mb-2 flex flex-wrap items-center gap-2">
                                    <h3 className="font-medium text-lt-text">
                                      {inspection.planogramName ||
                                        inspection.planogramId ||
                                        t("Planogram unavailable")}
                                    </h3>
                                    <span
                                      className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold ${statusStyles[inspection.status] || "border-lt-border text-lt-muted"}`}
                                    >
                                      {t(inspection.status)}
                                    </span>
                                  </div>
                                  <p className="text-sm text-lt-muted">
                                    {inspection.storeName ||
                                      inspection.storeId ||
                                      t("Store unavailable")}{" "}
                                    · {formatDateTime(inspection.createdAt)}
                                  </p>
                                </div>
                                <div className="sm:text-right">
                                  <p className="text-xl font-semibold tabular-nums text-[#3D8B41]">
                                    {inspection.blockComplianceScore === null
                                      ? t("Unavailable")
                                      : `${inspection.blockComplianceScore.toFixed(1)}%`}
                                  </p>
                                  <p className="mt-1 text-xs text-lt-dim">
                                    {t("Block Compliance")}
                                  </p>
                                </div>
                              </div>
                            </Link>
                          ))}
                        </div>
                      )}
                    </section>

                    <section>
                      <SectionLabel className="mb-5">
                        {t("Recently inspected stores")}
                      </SectionLabel>
                      <div className="lt-card divide-y divide-lt-border">
                        {dashboard.recentStores.length === 0 ? (
                          <p className="p-8 text-center text-sm text-lt-muted">
                            {t("No store activity in this range.")}
                          </p>
                        ) : (
                          dashboard.recentStores.map((store) => (
                            <div key={store.storeId} className="p-5">
                              <p className="font-medium text-lt-text">
                                {store.storeName || store.storeId}
                              </p>
                              <p className="mt-1 text-sm text-lt-muted">
                                {store.inspectionCount} {t("inspection")}
                                {store.inspectionCount === 1 ? "" : t("s")}
                              </p>
                              <p className="mt-1 text-xs text-lt-dim">
                                {t("Last: ")}
                                {formatDateTime(store.lastInspectionAt)}
                              </p>
                            </div>
                          ))
                        )}
                      </div>
                    </section>
                  </div>

                  <div className="mt-12 grid gap-4 sm:grid-cols-2">
                    <Link
                      to="/analyze"
                      className="lt-card lt-card-link block p-6"
                    >
                      <SectionLabel className="mb-3">
                        {t("Quick action")}
                      </SectionLabel>
                      <h3 className="text-lg font-medium text-lt-text">
                        {t("Analyze a Shelf")}
                      </h3>
                      <p className="mt-2 text-sm text-lt-muted">
                        {t("Upload a shelf image and start an inspection.")}
                      </p>
                    </Link>
                    <Link
                      to="/planograms"
                      className="lt-card lt-card-link block p-6"
                    >
                      <SectionLabel className="mb-3">
                        {t("Manage")}
                      </SectionLabel>
                      <h3 className="text-lg font-medium text-lt-text">
                        {t("Explore Planograms")}
                      </h3>
                      <p className="mt-2 text-sm text-lt-muted">
                        {t("Review active and draft shelf layouts.")}
                      </p>
                    </Link>
                  </div>
                </>
              )}
            </>
          )}
        </div>
      </main>
    </div>
  );
};

export default Overview;
