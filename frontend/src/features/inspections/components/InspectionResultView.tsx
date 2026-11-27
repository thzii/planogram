import React from "react";
import { Link } from "react-router-dom";
import { inspectionFailureMessage } from "../../../api/errors";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import Disclosure from "../../../components/ui/Disclosure";
import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import useInspectionPresentation from "../hooks/useInspectionPresentation";
import AuditSummary from "./AuditSummary";
import BlockComplianceView from "./BlockComplianceView";
import DetectionDetail from "./DetectionDetail";
import DetectionTable from "./DetectionTable";
import InspectionBlockSummary from "./InspectionBlockSummary";
import InspectionImage from "./InspectionImage";
import InspectionScores from "./InspectionScores";
import LegacyInspectionComparison from "./LegacyInspectionComparison";

const InspectionResultView: React.FC<{ id: string | undefined }> = ({ id }) => {
  useI18n();
  const view = useInspectionPresentation(id);
  const {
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
    planogram,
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
  } = view;

  return (
    <div className="page-results min-h-[60vh] bg-lt-bg ">
      <div className="pt-8 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          <div className="mb-8">
            <h1 className="font-space text-3xl sm:text-3xl md:text-3xl font-semibold text-lt-text">
              {loadedId === id
                ? snapshot?.planogramName ||
                  planogram?.name ||
                  t("Shelf Analysis")
                : t("Shelf Analysis")}
            </h1>
            {(snapshot?.storeName || store?.storeName) && (
              <p className="mt-3 text-sm text-lt-muted">
                {[
                  snapshot?.storeName || store?.storeName,
                  snapshot?.zoneName ||
                    snapshot?.zoneCode ||
                    planogram?.zoneName,
                ]
                  .filter(Boolean)
                  .join(" · ")}
              </p>
            )}
          </div>

          {loading || loadedId !== id ? (
            <p className="text-lt-muted">{t("Loading results...")}</p>
          ) : error ? (
            <div className="lt-card p-6">
              <Alert className="text-red-600">{error}</Alert>
              <Button className="mt-4 text-lt-text" onClick={refresh}>
                {t("Retry")}
              </Button>
            </div>
          ) : session?.status !== "COMPLETED" ? (
            <div className="lt-card p-6">
              <p role="status" className="text-lt-text">
                {session?.status === "FAILED"
                  ? t("Analysis failed. {value0}", {
                      value0: inspectionFailureMessage(session.failureReason),
                    })
                  : session?.status === "PENDING" ||
                      session?.status === "PROCESSING"
                    ? t("Analysis is still processing.")
                    : t("Session status: {value0}", {
                        value0: t(session?.status || "Not provided"),
                      })}
              </p>
              <Button className="mt-4 text-lt-text" onClick={refresh}>
                {t("Refresh status")}
              </Button>
              {submitted && session?.status !== "FAILED" && id && (
                <Link
                  to={`/processing/${encodeURIComponent(id)}`}
                  className="ml-5 text-lt-text"
                >
                  {t("Resume processing")}
                </Link>
              )}
              <Link to="/analyze" className="ml-5 text-lt-text">
                {t("Analyze another shelf")}
              </Link>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
              <div className="lg:col-start-3 lg:row-start-1">
                <InspectionScores
                  session={session}
                  compliance={compliance}
                  auditComparison={auditComparison}
                  facingComparison={facingComparison}
                  blockComparison={blockComparison}
                  legacyComparison={legacyComparison}
                  valueOrUnavailable={valueOrUnavailable}
                  percentOrUnavailable={percentOrUnavailable}
                />
              </div>
              <div className="space-y-6 lg:col-span-2 lg:col-start-1 lg:row-start-1 lg:row-span-2">
                <InspectionImage
                  selectedDetection={selectedDetection}
                  setSelectedDetection={setSelectedDetection}
                  selectedObservedBlock={selectedObservedBlock}
                  setSelectedObservedBlock={setSelectedObservedBlock}
                  imageLoaded={imageLoaded}
                  setImageLoaded={setImageLoaded}
                  imageError={imageError}
                  setImageError={setImageError}
                  showLabels={showLabels}
                  setShowLabels={setShowLabels}
                  markImageUnavailable={markImageUnavailable}
                  session={session}
                  detections={detections}
                  nameFor={nameFor}
                  observedByObjectId={observedByObjectId}
                  imageUrl={imageUrl}
                />

                {blockComparison ? (
                  <BlockComplianceView
                    comparison={blockComparison}
                    productNameFor={nameFor}
                    skuFor={skuFor}
                    selectedObservedBlockId={selectedObservedBlock}
                    onSelectObservedBlock={(blockId) => {
                      setSelectedObservedBlock(blockId);
                      setSelectedDetection(null);
                    }}
                  />
                ) : (
                  <LegacyInspectionComparison
                    legacyComparison={legacyComparison}
                    unsupportedComparison={unsupportedComparison}
                    valueOrUnavailable={valueOrUnavailable}
                    nameFor={nameFor}
                    planogram={planogram}
                  />
                )}

                <DetectionTable
                  setSelectedDetection={setSelectedDetection}
                  detections={detections}
                  nameFor={nameFor}
                  valueOrUnavailable={valueOrUnavailable}
                />
              </div>

              <div className="space-y-4 lg:col-start-3 lg:row-start-2">
                {auditComparison && (
                  <AuditSummary
                    comparison={auditComparison}
                    onSelectObject={(id) => {
                      setSelectedDetection(id);
                      setSelectedObservedBlock(
                        observedByObjectId.get(id)?.observedBlockId ?? null,
                      );
                    }}
                  />
                )}
                <InspectionBlockSummary
                  session={session}
                  detections={detections}
                  compliance={compliance}
                  blockComparison={blockComparison}
                  legacyComparison={legacyComparison}
                  valueOrUnavailable={valueOrUnavailable}
                />

                {selected && (
                  <DetectionDetail
                    setSelectedDetection={setSelectedDetection}
                    selected={selected}
                    nameFor={nameFor}
                    issuesFor={issuesFor}
                    percentOrUnavailable={percentOrUnavailable}
                  />
                )}

                {metadataError && (
                  <Alert className="text-sm text-red-600">
                    {metadataError}
                  </Alert>
                )}
                <Disclosure title="Inspection details" className="mt-4">
                  <p className="text-xs text-lt-muted">
                    {t("Session:")} {id}
                  </p>
                  {t("Planogram: ")}
                  {session.context?.planogramID || t("Unavailable")}
                  <br />
                  {t("Store: ")}
                  {session.context?.storeID || t("Unavailable")}
                  <br />
                  {t("Snapshot:")}{" "}
                  {snapshot?.snapshotVersion ||
                    t("Legacy session — current metadata fallback may apply")}
                  <br />
                  {t("Snapshot captured: ")}
                  {snapshot?.capturedAt || t("Unavailable")}
                  <br />
                  {t("Created: ")}
                  {session.createdAt || t("Unavailable")}
                  <br />
                  {t("Completed: ")}
                  {session.completedAt || t("Unavailable")}
                  <br />
                  {t("Image:")}{" "}
                  {session.mediaAsset?.imageWidth &&
                  session.mediaAsset?.imageHeight
                    ? `${session.mediaAsset.imageWidth} × ${session.mediaAsset.imageHeight}`
                    : t("Dimensions unavailable")}
                </Disclosure>
                <Link
                  to="/analyze"
                  className="lt-card lt-card-link block p-4 text-center text-lt-muted text-sm"
                >
                  {t("Analyze Another Shelf")}
                </Link>
                <Link
                  to={
                    session.context?.planogramID
                      ? `/planograms/${encodeURIComponent(session.context.planogramID)}`
                      : "/planograms"
                  }
                  className="lt-card lt-card-link block p-4 text-center text-lt-muted text-sm"
                >
                  {t("View Planogram")}
                </Link>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default InspectionResultView;
