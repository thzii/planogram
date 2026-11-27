import { useCallback, useState } from "react";
import { t } from "../../../i18n/core";
import { resultLabels } from "../resultPresentation";
import useInspectionResult from "./useInspectionResult";

export default function useInspectionPresentation(id: string | undefined) {
  const [selectedDetection, setSelectedDetection] = useState<string | null>(
    null,
  );
  const [selectedObservedBlock, setSelectedObservedBlock] = useState<
    string | null
  >(null);
  const [imageLoaded, setImageLoaded] = useState(false);
  const [imageError, setImageError] = useState(false);
  const [showLabels, setShowLabels] = useState(false);
  const markImageUnavailable = useCallback(() => setImageError(true), []);
  const onSessionLoaded = useCallback(() => {
    setSelectedDetection(null);
    setSelectedObservedBlock(null);
    setImageLoaded(false);
    setImageError(false);
  }, []);
  const {
    result,
    planogram,
    products,
    store,
    metadataError,
    loading,
    loadedId,
    error,
    refresh,
  } = useInspectionResult(id, onSessionLoaded);
  const session = result?.session;
  const detections = session?.detectedObjects ?? [];
  const selected = detections.find((d) => d.objectID === selectedDetection);
  const snapshot = session?.inspectionSnapshot;
  const { nameFor, skuFor, issuesFor } = resultLabels(
    session,
    products,
    planogram,
  );
  const submitted = result?.submitted;
  const compliance = session?.complianceResult;
  const auditComparison =
    compliance?.modelVersion === "planogram-audit-v4" ? compliance : null;
  const facingComparison =
    compliance?.modelVersion === "planogram-compliance-v3" || auditComparison
      ? compliance
      : null;
  const blockComparison =
    compliance?.modelVersion === "block-compliance-v2" || facingComparison
      ? compliance
      : null;
  const legacyComparison =
    compliance?.modelVersion === "quantity-presence-v1" ? compliance : null;
  const unsupportedComparison =
    compliance && !blockComparison && !legacyComparison ? compliance : null;
  const observedByObjectId = new Map(
    (blockComparison?.observedBlocks ?? []).flatMap((block) =>
      (block.objectIds ?? []).map((objectId) => [objectId, block] as const),
    ),
  );
  const imageUrl = session?.mediaAsset?.originalImageUrl;
  const valueOrUnavailable = (value: number | null | undefined) =>
    value == null ? t("Unavailable") : value;
  const percentOrUnavailable = (value: number | null | undefined) =>
    value == null ? t("Unavailable") : `${value.toFixed(1)}%`;

  return {
    selectedDetection,
    setSelectedDetection,
    selectedObservedBlock,
    setSelectedObservedBlock,
    imageLoaded,
    setImageLoaded,
    imageError,
    setImageError,
    showLabels,
    setShowLabels,
    markImageUnavailable,
    result,
    planogram,
    products,
    store,
    metadataError,
    loading,
    loadedId,
    error,
    refresh,
    session,
    detections,
    selected,
    snapshot,
    nameFor,
    skuFor,
    issuesFor,
    submitted,
    compliance,
    auditComparison,
    facingComparison,
    blockComparison,
    legacyComparison,
    unsupportedComparison,
    observedByObjectId,
    imageUrl,
    valueOrUnavailable,
    percentOrUnavailable,
  };
}
