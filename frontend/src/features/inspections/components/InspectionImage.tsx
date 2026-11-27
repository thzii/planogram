import MediaImage from "../../../components/MediaImage";
import Button from "../../../components/ui/Button";
import { t } from "../../../i18n/core";
import { blockStatusColor } from "../resultPresentation";

import type useInspectionPresentation from "../hooks/useInspectionPresentation";
type Props = Omit<
  Pick<
    ReturnType<typeof useInspectionPresentation>,
    | "selectedDetection"
    | "setSelectedDetection"
    | "selectedObservedBlock"
    | "setSelectedObservedBlock"
    | "imageLoaded"
    | "setImageLoaded"
    | "imageError"
    | "setImageError"
    | "showLabels"
    | "setShowLabels"
    | "markImageUnavailable"
    | "session"
    | "detections"
    | "nameFor"
    | "observedByObjectId"
    | "imageUrl"
  >,
  "session"
> & {
  session: NonNullable<ReturnType<typeof useInspectionPresentation>["session"]>;
};
export default function InspectionImage({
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
  session,
  detections,
  nameFor,
  observedByObjectId,
  imageUrl,
}: Props) {
  return (
    <div className="result-viewer">
      <div className="px-5 py-4 border-b border-lt-border flex flex-wrap items-center justify-between gap-3 text-xs text-lt-muted">
        <span>{t("Shelf Analysis")}</span>
        <div className="flex items-center gap-4">
          <label className="inline-flex cursor-pointer items-center gap-2">
            <input
              type="checkbox"
              checked={showLabels}
              onChange={(event) => setShowLabels(event.target.checked)}
              disabled={!imageLoaded || detections.length === 0}
              className="h-4 w-4 accent-brand"
            />
            {t("Show labels")}
          </label>
          <span>{t(session.status)}</span>
        </div>
      </div>
      {/* Auto height gives the overlay exactly the uncropped image's aspect ratio. */}
      <div className="relative bg-lt-elevated">
        {imageUrl && !imageError ? (
          <MediaImage
            src={imageUrl}
            alt={t("Analyzed shelf")}
            className="block w-full h-auto"
            onUnavailable={markImageUnavailable}
            onLoad={() => setImageLoaded(true)}
            onError={() => {
              setImageLoaded(false);
              setImageError(true);
            }}
          />
        ) : (
          <p className="p-12 text-center text-lt-muted">
            {imageError
              ? t("The analyzed image could not be loaded.")
              : t("Authoritative image unavailable for this session.")}
          </p>
        )}
        {imageLoaded &&
          detections.map((detection) => {
            const observed = observedByObjectId.get(detection.objectID);
            const status = detection.complianceStatus || observed?.status;
            const selectedBlock =
              selectedObservedBlock &&
              observed?.observedBlockId === selectedObservedBlock;
            const dimmed = selectedObservedBlock && !selectedBlock;
            return (
              <Button
                key={detection.objectID}
                type="button"
                aria-label={`${nameFor(detection.productID)}, ${status || "status unavailable"}`}
                onClick={() => {
                  setSelectedDetection(detection.objectID);
                  setSelectedObservedBlock(observed?.observedBlockId ?? null);
                }}
                data-selected={
                  selectedDetection === detection.objectID || selectedBlock
                    ? true
                    : undefined
                }
                className={`detection-box group absolute border-2 hover:z-20 focus:z-20 ${selectedBlock ? "z-10" : ""}`}
                style={{
                  left: `${detection.bboxX}%`,
                  top: `${detection.bboxY}%`,
                  width: `${detection.bboxW}%`,
                  height: `${detection.bboxH}%`,
                  borderColor: blockStatusColor(status),
                  opacity: dimmed ? 0.25 : 1,
                }}
              >
                <span
                  className={`pointer-events-none absolute -top-5 left-0 max-w-[180px] truncate bg-white/95 text-lt-text text-[9px] whitespace-nowrap px-1 shadow-sm ${showLabels || selectedDetection === detection.objectID ? "" : "invisible group-hover:visible group-focus-visible:visible"}`}
                >
                  {nameFor(detection.productID)}
                  {detection.recognitionSimilarity != null
                    ? ` · sim ${detection.recognitionSimilarity.toFixed(2)}`
                    : ""}
                  {detection.detectedRowIndex != null
                    ? ` · row ${detection.detectedRowIndex}`
                    : ""}
                </span>
              </Button>
            );
          })}
      </div>
    </div>
  );
}
