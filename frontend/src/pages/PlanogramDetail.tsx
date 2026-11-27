import React, { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { planogramEditorRoles } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import type { PlanogramResponse, PlanogramStatus } from "../api/planograms";
import { fetchPlanogram, updatePlanogramStatus } from "../api/planograms";
import { useAuth } from "../auth/authContext";
import { useFeedback } from "../components/feedback/feedbackContext";
import MediaImage from "../components/MediaImage";
import SectionLabel from "../components/SectionLabel";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import Disclosure from "../components/ui/Disclosure";
import { lifecycleTransitions } from "../features/planograms/lifecycle";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";

const PlanogramDetail: React.FC = () => {
  useI18n();
  const { id } = useParams<{ id: string }>();
  const { confirm, notify } = useFeedback();
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const isAdmin = user?.role === "ADMIN";

  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [loadedId, setLoadedId] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    if (!id) {
      return () => controller.abort();
    }
    fetchPlanogram(id, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setPlanogram(data);
          setError(null);
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted)
          setError(apiErrorMessage(err, t("Failed to load planogram.")));
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
          setLoadedId(id);
        }
      });
    return () => controller.abort();
  }, [id]);

  if (!id) return <Alert>{t("Planogram ID is missing.")}</Alert>;

  if (loading || loadedId !== id) {
    return (
      <div className="page-planogramdetail min-h-[60vh] bg-lt-bg flex items-center justify-center">
        <p className="text-lt-muted">{t("Loading...")}</p>
      </div>
    );
  }

  if (error || !planogram) {
    return (
      <div className="page-planogramdetail min-h-[60vh] bg-lt-bg flex items-center justify-center">
        <div className="text-center">
          <Alert className="text-lt-muted">
            {error || t("Planogram not found")}
          </Alert>
        </div>
      </div>
    );
  }

  const handleAnalyze = () => {
    navigate(
      `/analyze?planogramId=${encodeURIComponent(planogram.planogramId)}`,
    );
  };

  const changeStatus = async (target: PlanogramStatus) => {
    if (
      !planogram ||
      actionBusy ||
      !(await confirm({
        title: t("Update planogram status?"),
        description: t(
          "Change {value0} from {value1} to {value2}. This changes its availability for inspections.",
          {
            value0: planogram.code,
            value1: t(planogram.status),
            value2: t(target),
          },
        ),
        confirmLabel: t("Update status"),
      }))
    )
      return;
    setActionBusy(true);
    setActionError(null);
    try {
      setPlanogram(await updatePlanogramStatus(planogram.planogramId, target));
      notify(t("Planogram status updated to {value0}.", { value0: t(target) }));
    } catch (err) {
      setActionError(
        apiErrorMessage(err, t("Failed to change Planogram status.")),
      );
    } finally {
      setActionBusy(false);
    }
  };

  const rowCount = Math.max(
    1,
    planogram.layout?.rows ?? 0,
    ...planogram.products.map((product) => product.expectedRow ?? 0),
  );
  const shelves = Array.from({ length: rowCount }, (_, index) =>
    planogram.products
      .filter((product) => (product.expectedRow ?? 1) === index + 1)
      .sort(
        (left, right) => (left.expectedOrder ?? 0) - (right.expectedOrder ?? 0),
      ),
  );

  return (
    <div className="page-planogramdetail min-h-[60vh] bg-lt-bg ">
      <div className="pt-8 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-8">
            <div className="flex items-center gap-4">
              <h1
                className="font-space text-3xl sm:text-3xl md:text-3xl font-semibold text-lt-text"
                style={{ letterSpacing: "-0.04em" }}
              >
                {planogram.name}
              </h1>
              <span className="text-[10px] tracking-wider uppercase font-semibold text-[#3D8B41] bg-[#3D8B41]/10 px-2.5 py-1 rounded-full">
                {t(planogram.status)}
              </span>
            </div>
          </div>

          {/* Planogram Info */}
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-12">
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                {t("Category")}
              </span>
              <span className="text-lt-text font-medium">
                {[
                  ...new Set(
                    planogram.products
                      .map((p) => p.categoryName)
                      .filter(Boolean),
                  ),
                ].join(", ") || t("Not provided")}
              </span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                {t("Rows")}
              </span>
              <span className="text-lt-text font-medium">
                {planogram.layout?.rows ?? "—"}
              </span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                {t("Columns")}
              </span>
              <span className="text-lt-text font-medium">
                {planogram.layout?.columns ?? "—"}
              </span>
            </div>
            <div className="lt-card p-5">
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-2">
                {t("Products")}
              </span>
              <span className="text-lt-text font-medium">
                {planogram.products.length}
              </span>
            </div>
          </div>

          <Disclosure title="Audit policy" className="lt-card p-5">
            <p>
              {t("Facing requirement")}:{" "}
              {t(
                planogram.compliancePolicy?.facingMode === "MINIMUM"
                  ? "Minimum count"
                  : "Exact count",
              )}
            </p>
            <p>
              {t("Allowed extras")}:{" "}
              {planogram.compliancePolicy?.allowedProductIds.length ?? 0}
            </p>
            <p>
              {t("Adjacency rules")}:{" "}
              {planogram.compliancePolicy?.adjacencyRules.length ?? 0}
            </p>
          </Disclosure>

          {/* Expected Shelf Layout */}
          <div className="lt-card p-6 mb-8">
            <SectionLabel className="mb-6">{t("Shelf layout")}</SectionLabel>

            <div className="space-y-4 mb-8">
              {shelves.map((blocks, rowIndex) => (
                <div
                  key={rowIndex}
                  className="rounded-xl border-2 border-[#0F1115]/15 bg-lt-elevated p-3"
                >
                  <p className="text-[10px] uppercase tracking-[0.18em] text-lt-dim mb-2">
                    {t("Shelf ")}
                    {rowIndex + 1}
                  </p>
                  <div className="flex gap-3 min-h-20 overflow-x-auto">
                    {blocks.length === 0 ? (
                      <div className="flex-1 grid place-items-center text-xs text-lt-dim border border-dashed border-lt-border rounded-lg">
                        {t("Empty")}
                      </div>
                    ) : (
                      blocks.map((block, blockIndex) => (
                        <div
                          key={block.planogramProductId}
                          className="min-w-32 flex-1 max-w-52 rounded-lg bg-white border border-lt-border p-3 text-center"
                        >
                          {(block.thumbnailUrl || block.referenceImageUrl) && (
                            <MediaImage
                              src={
                                block.thumbnailUrl || block.referenceImageUrl!
                              }
                              alt=""
                              className="w-full h-16 object-contain mb-2"
                            />
                          )}
                          <p className="text-[10px] text-lt-dim">
                            {t("Block ")}
                            {blockIndex + 1}
                          </p>
                          <p className="font-medium text-sm text-lt-text truncate">
                            {block.productName || block.productId}
                          </p>
                          <p className="text-[10px] font-mono text-lt-muted truncate">
                            {block.skuCode || block.productId}
                          </p>
                          <p className="mt-1 text-[10px] text-brand">
                            {t("Qty ")}
                            {block.expectedQuantity ?? 1}
                          </p>
                        </div>
                      ))
                    )}
                  </div>
                </div>
              ))}
            </div>

            <Disclosure title="Product list" className="mt-4">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm text-lt-muted">
                  <thead>
                    <tr>
                      {[
                        "Product",
                        "SKU",
                        "Expected facings",
                        "Row",
                        "Order",
                        "Position",
                      ].map((label) => (
                        <th key={label} className="p-3">
                          {t(label)}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {planogram.products.map((product) => (
                      <tr
                        key={product.planogramProductId}
                        className="border-t border-lt-border"
                      >
                        <td className="p-3">
                          {product.referenceImageUrl && (
                            <MediaImage
                              src={product.referenceImageUrl}
                              alt=""
                              className="w-10 h-10 object-contain inline-block mr-2"
                            />
                          )}
                          {product.productName || product.productId}
                        </td>
                        <td className="p-3">{product.skuCode ?? "—"}</td>
                        <td className="p-3">
                          {product.expectedQuantity ?? "—"}
                        </td>
                        <td className="p-3">{product.expectedRow ?? "—"}</td>
                        <td className="p-3">{product.expectedOrder ?? "—"}</td>
                        <td className="p-3">
                          {product.expectedPosition ?? "—"}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {planogram.products.length === 0 && (
                  <p className="text-lt-muted py-4">
                    {t("No product expectations provided.")}
                  </p>
                )}
              </div>
            </Disclosure>
            <Disclosure title="Planogram details">
              {" "}
              <p className="mt-4 text-sm text-lt-muted">
                {t("Store: ")}
                {planogram.storeId} {t("· Zone: ")}
                {planogram.zoneName || "—"} ({planogram.zoneCode || "—"})
              </p>
              <p className="mt-2 text-sm text-lt-muted">
                {t("Valid: ")}
                {planogram.validFrom || "—"} {t("to ")}
                {planogram.validTo || "—"} {t("· Status: ")}
                {t(planogram.status)}
              </p>
            </Disclosure>
          </div>

          {/* Actions */}
          {actionError && (
            <Alert className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
              {actionError}
            </Alert>
          )}
          <div className="flex flex-wrap gap-3">
            {user &&
              planogramEditorRoles.includes(user.role) &&
              ["DRAFT", "INACTIVE"].includes(planogram.status) && (
                <Link
                  to={`/planograms/${encodeURIComponent(planogram.planogramId)}/edit`}
                  state={{
                    returnTo: location.pathname + location.search,
                    returnState: location.state,
                  }}
                  className="bg-brand hover:bg-brand-hover text-white text-sm font-medium px-6 py-3 rounded-full transition-colors flex items-center"
                >
                  {t("Edit Planogram")}
                </Link>
              )}
            {planogram.status === "ACTIVE" && (
              <Button
                onClick={handleAnalyze}
                className="bg-brand hover:bg-brand-hover text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-brand/25 focus:outline-none"
              >
                {t("Analyze Shelf")}
              </Button>
            )}
            <Link
              to="/history"
              className="lt-card bg-lt-surface text-lt-muted hover:text-lt-text text-sm font-medium px-6 py-3 rounded-full transition-colors flex items-center"
            >
              {t("View History")}
            </Link>
            {isAdmin &&
              lifecycleTargets(planogram.status as PlanogramStatus).map(
                (target) => (
                  <Button
                    key={target}
                    disabled={actionBusy}
                    onClick={() => void changeStatus(target)}
                    className="rounded-full border border-lt-border px-4 py-2 text-sm text-brand disabled:opacity-40"
                  >
                    {t("Set ")}
                    {t(target)}
                  </Button>
                ),
              )}
          </div>
        </div>
      </div>
    </div>
  );
};

const lifecycleTargets = (
  status: PlanogramStatus,
): readonly PlanogramStatus[] => lifecycleTransitions[status] ?? [];

export default PlanogramDetail;
