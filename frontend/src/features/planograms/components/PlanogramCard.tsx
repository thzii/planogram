import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import PlanogramPreview from "./PlanogramPreview";
import { Link, useLocation } from "react-router-dom";
import {
  ArrowUpRight,
  Columns3,
  Copy,
  Layers,
  ScanLine,
  Store,
} from "lucide-react";
import type {
  PlanogramResponse,
  PlanogramStatus,
} from "../../../api/planograms";
import Button from "../../../components/ui/Button";
import { lifecycleTransitions } from "../lifecycle";

type Props = {
  planogram: PlanogramResponse;
  storeName: string;
  isAdmin: boolean;
  canEdit: boolean;
  busy: boolean;
  onDuplicate: () => void;
  onStatusChange: (status: PlanogramStatus) => void;
};
const statusStyles: Record<string, string> = {
  ACTIVE: "bg-emerald-50 text-emerald-700 border-emerald-200",
  DRAFT: "bg-blue-50 text-blue-700 border-blue-200",
  INACTIVE: "bg-slate-50 text-slate-600 border-slate-200",
  EXPIRED: "bg-amber-50 text-amber-700 border-amber-200",
};
export default function PlanogramCard({
  planogram,
  storeName,
  isAdmin,
  canEdit,
  busy,
  onDuplicate,
  onStatusChange,
}: Props) {
  useI18n();
  const detailPath = `/planograms/${encodeURIComponent(planogram.planogramId)}`;
  const editable =
    canEdit &&
    (planogram.status === "DRAFT" || planogram.status === "INACTIVE");
  const location = useLocation();
  return (
    <article className="planogram-object">
      <PlanogramPreview planogram={planogram} />
      <div className="planogram-object-body">
        <div className="mb-5 flex items-center justify-between gap-3">
          <span className="eyebrow">{t("Shelf layout")}</span>
          <span
            className={`rounded-md border px-2 py-1 text-[10px] font-semibold capitalize ${statusStyles[planogram.status] || statusStyles.INACTIVE}`}
          >
            {t(planogram.status.toLowerCase())}
          </span>
        </div>
        <p className="mb-2 font-mono text-[11px] text-lt-muted">
          {planogram.code}
        </p>
        <Link
          state={{ returnTo: location.pathname + location.search }}
          to={detailPath}
          className="text-lg font-semibold text-lt-text hover:text-brand"
        >
          {planogram.name}
        </Link>
        <p className="mt-2 text-xs text-lt-muted">
          {planogram.zoneName || t("No zone specified")}
        </p>
        <div className="mb-5 mt-5 space-y-3 border-t border-lt-border pt-4 text-xs text-lt-muted">
          <p className="flex items-center gap-2">
            <Store className="h-3.5 w-3.5" />
            {storeName}
          </p>
          <div className="flex flex-wrap gap-5">
            <span className="flex items-center gap-2">
              <Columns3 className="h-3.5 w-3.5" />
              {planogram.layout?.rows ?? "—"} ×{" "}
              {planogram.layout?.columns ?? "—"} {t("layout")}
            </span>
            <span className="flex items-center gap-2">
              <Layers className="h-3.5 w-3.5" />
              {planogram.products.length} {t("blocks")}
            </span>
          </div>
        </div>
        <div className="mt-auto flex flex-wrap items-center gap-2 border-t border-lt-border pt-4">
          <Link
            state={{ returnTo: location.pathname + location.search }}
            to={detailPath}
            className="inline-flex items-center gap-1 text-xs font-semibold text-brand"
          >
            {t("View layout")}
            <ArrowUpRight className="h-3.5 w-3.5" />
          </Link>
          {editable && (
            <Link
              state={{ returnTo: location.pathname + location.search }}
              to={`${detailPath}/edit`}
              className="ml-auto rounded-lg border border-lt-border px-3 py-2 text-xs font-medium text-lt-muted"
            >
              {t("Edit")}
            </Link>
          )}
          {planogram.status === "ACTIVE" && (
            <Link
              state={{ returnTo: location.pathname + location.search }}
              to={`/analyze?planogramId=${encodeURIComponent(planogram.planogramId)}`}
              className="ml-auto inline-flex items-center gap-1 rounded-lg bg-brand px-3 py-2 text-xs text-white"
            >
              <ScanLine className="h-3.5 w-3.5" />
              {t("Analyze")}
            </Link>
          )}
          {isAdmin && (
            <Button
              type="button"
              disabled={busy}
              onClick={onDuplicate}
              className="inline-flex items-center gap-1.5 rounded-lg border border-lt-border px-3 py-2 text-xs text-lt-muted"
            >
              <Copy className="h-3 w-3" />
              {t("Duplicate")}
            </Button>
          )}
        </div>
        {isAdmin && (
          <div className="mt-4 flex flex-wrap gap-3 border-t border-dashed border-lt-border pt-3">
            {(
              lifecycleTransitions[planogram.status as PlanogramStatus] || []
            ).map((target) => (
              <Button
                key={target}
                type="button"
                disabled={busy}
                onClick={() => onStatusChange(target)}
                className="text-[11px] font-medium text-lt-muted hover:text-brand"
              >
                {t("Set ")}
                {t(target)}
              </Button>
            ))}
          </div>
        )}
      </div>
    </article>
  );
}
