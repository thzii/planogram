import { CheckCircle2, CircleHelp, LoaderCircle } from "lucide-react";
import { useI18n } from "../../../i18n/useI18n";
import type { RecognitionState } from "../hooks/useProducts";

export default function RecognitionBadge({
  state,
}: {
  state?: RecognitionState;
}) {
  const { t } = useI18n();
  const status = state?.status ?? "LOADING";
  const label = !state
    ? t("Checking recognition...")
    : status === "READY"
      ? t("Recognition ready ({value0}/{value1})", {
          value0: state.ready,
          value1: state.total,
        })
      : t(
          status === "PROCESSING"
            ? "Embedding processing"
            : status === "FAILED"
              ? "Embedding failed"
              : status === "INACTIVE"
                ? "Recognition disabled"
                : status === "NEEDS_IMAGES"
                  ? "Reference images required"
                  : "Recognition status unavailable",
        );
  const Icon =
    status === "READY"
      ? CheckCircle2
      : status === "LOADING" || status === "PROCESSING"
        ? LoaderCircle
        : CircleHelp;
  return (
    <div className="recognition-badge" data-status={status}>
      <Icon
        aria-hidden="true"
        className={
          status === "LOADING" || status === "PROCESSING"
            ? "animate-spin"
            : undefined
        }
      />
      <span>{label}</span>
    </div>
  );
}
