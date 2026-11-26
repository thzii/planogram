import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import React, { useState, useCallback } from "react";
import { Link } from "react-router-dom";
import MediaImage from "../../../components/MediaImage";
import SectionLabel from "../../../components/SectionLabel";
import BlockComplianceView from "./BlockComplianceView";
import { inspectionFailureMessage } from "../../../api/errors";
import useInspectionResult from "../hooks/useInspectionResult";
import { blockStatusColor, resultLabels } from "../resultPresentation";

const InspectionResultView: React.FC<{ id: string | undefined }> = ({ id }) => {
  useI18n();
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
  const blockComparison =
    compliance?.modelVersion === "block-compliance-v2" ? compliance : null;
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

  return (
    <div className="page-results min-h-[60vh] bg-lt-bg ">
      <div className="pt-8 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          <div className="mb-8">
            <SectionLabel className="mt-6 mb-4 block">
              {t("Analysis Result")}
            </SectionLabel>
            <h1 className="font-space text-3xl sm:text-3xl md:text-3xl font-semibold text-lt-text">
              {loadedId === id
                ? snapshot?.planogramName ||
                  planogram?.name ||
                  t("Shelf Analysis")
                : t("Shelf Analysis")}
            </h1>
            <p className="mt-3 text-sm text-lt-muted">
              {t("Session: ")}
              {id}
              {snapshot?.storeName
                ? ` · Store: ${snapshot.storeName}`
                : store?.storeName
                  ? ` · Store: ${store.storeName}`
                  : session?.context?.storeID
                    ? ` · Store: ${session.context.storeID}`
                    : ""}
              {snapshot?.zoneName || snapshot?.zoneCode
                ? ` · Zone: ${snapshot.zoneName || snapshot.zoneCode}`
                : planogram?.zoneName || planogram?.zoneCode
                  ? ` · Zone: ${planogram.zoneName || planogram.zoneCode}`
                  : ""}
            </p>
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
              <div className="lg:col-span-2 space-y-6">
                <div className="result-viewer">
                  <div className="px-5 py-4 border-b border-lt-border flex flex-wrap items-center justify-between gap-3 text-xs text-lt-muted">
                    <span>{t("Shelf Analysis")}</span>
                    <div className="flex items-center gap-4">
                      <label className="inline-flex cursor-pointer items-center gap-2">
                        <input
                          type="checkbox"
                          checked={showLabels}
                          onChange={(event) =>
                            setShowLabels(event.target.checked)
                          }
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
                          : t(
                              "Authoritative image unavailable for this session.",
                            )}
                      </p>
                    )}
                    {imageLoaded &&
                      detections.map((detection) => {
                        const observed = observedByObjectId.get(
                          detection.objectID,
                        );
                        const status =
                          detection.complianceStatus || observed?.status;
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
                              setSelectedObservedBlock(
                                observed?.observedBlockId ?? null,
                              );
                            }}
                            data-selected={
                              selectedDetection === detection.objectID ||
                              selectedBlock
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
                  <div className="lt-card p-6">
                    <SectionLabel className="mb-4">
                      {t("Expected vs Actual")}
                    </SectionLabel>
                    {legacyComparison ? (
                      <>
                        <p className="text-sm text-lt-muted mb-4">
                          {t(
                            "Quantities use recognized objects. Observed rows and orders describe visible geometry; placement compliance is unavailable.",
                          )}
                        </p>
                        <div className="overflow-x-auto">
                          <table className="w-full text-sm text-left text-lt-muted">
                            <thead>
                              <tr>
                                {[
                                  "Product",
                                  t("Expected quantity"),
                                  t("Recognized quantity"),
                                  "Missing",
                                  "Extra",
                                  t("Expected row / order"),
                                  t("Observed rows / orders"),
                                  t("Position text"),
                                  t("Quantity / presence status"),
                                ].map((title) => (
                                  <th key={title} className="p-2">
                                    {t(title)}
                                  </th>
                                ))}
                              </tr>
                            </thead>
                            <tbody>
                              {(legacyComparison.products ?? []).map(
                                (product) => (
                                  <tr
                                    key={product.productId}
                                    className="border-t border-lt-border"
                                  >
                                    <td className="p-2">
                                      {product.productName ||
                                        nameFor(product.productId)}
                                    </td>
                                    <td className="p-2">
                                      {valueOrUnavailable(
                                        product.expectedQuantity,
                                      )}
                                    </td>
                                    <td className="p-2">
                                      {product.actualQuantity}
                                    </td>
                                    <td className="p-2">
                                      {valueOrUnavailable(
                                        product.missingQuantity,
                                      )}
                                    </td>
                                    <td className="p-2">
                                      {valueOrUnavailable(
                                        product.extraQuantity,
                                      )}
                                    </td>
                                    <td className="p-2">
                                      {valueOrUnavailable(product.expectedRow)}{" "}
                                      /{" "}
                                      {valueOrUnavailable(
                                        product.expectedOrder,
                                      )}
                                    </td>
                                    <td className="p-2">
                                      {product.observedRows?.length
                                        ? product.observedRows.join(", ")
                                        : t("No recognized objects")}{" "}
                                      /{" "}
                                      {product.observedOrders?.length
                                        ? product.observedOrders.join(", ")
                                        : t("No recognized objects")}
                                    </td>
                                    <td className="p-2">
                                      {product.expectedPosition ||
                                        t("Unspecified")}
                                    </td>
                                    <td className="p-2">{t(product.status)}</td>
                                  </tr>
                                ),
                              )}
                            </tbody>
                          </table>
                        </div>
                        {!legacyComparison.products?.length && (
                          <p className="text-sm text-lt-muted">
                            {t("No expected or recognized products.")}
                          </p>
                        )}
                      </>
                    ) : unsupportedComparison ? (
                      <p role="status" className="text-sm text-lt-muted">
                        {t("Comparator version “")}
                        {unsupportedComparison.modelVersion}
                        {t(
                          "” is not supported by this Results UI. The persisted result was not recalculated.",
                        )}
                      </p>
                    ) : (
                      <p className="text-sm text-lt-muted">
                        {t(
                          "No compliance result was persisted for this completed session.",
                        )}
                      </p>
                    )}
                    {planogram && (
                      <Link
                        to={`/planograms/${planogram.planogramId}`}
                        className="mt-4 block text-sm text-brand"
                      >
                        {t("View current planogram expectations")}
                      </Link>
                    )}
                  </div>
                )}

                <div className="lt-card p-6">
                  <SectionLabel className="mb-4">
                    {t("Detections")}
                  </SectionLabel>
                  {detections.length === 0 ? (
                    <p className="text-sm text-lt-muted">
                      {t("No detections returned.")}
                    </p>
                  ) : (
                    <div className="overflow-x-auto">
                      <table className="w-full text-sm text-left text-lt-muted">
                        <thead>
                          <tr>
                            <th className="p-2">{t("Product")}</th>
                            <th className="p-2">{t("Detection confidence")}</th>
                            <th className="p-2">{t("Similarity")}</th>
                            <th className="p-2">{t("Observed row / order")}</th>
                            <th className="p-2">{t("Classification")}</th>
                          </tr>
                        </thead>
                        <tbody>
                          {detections.map((d) => (
                            <tr
                              key={d.objectID}
                              className="border-t border-lt-border"
                            >
                              <td className="p-2">
                                <Button
                                  onClick={() =>
                                    setSelectedDetection(d.objectID)
                                  }
                                >
                                  {nameFor(d.productID)}
                                </Button>
                              </td>
                              <td className="p-2">
                                {d.confidenceScore == null
                                  ? t("Unavailable")
                                  : `${(d.confidenceScore * 100).toFixed(1)}%`}
                              </td>
                              <td className="p-2">
                                {d.recognitionSimilarity == null
                                  ? t("Unavailable")
                                  : d.recognitionSimilarity.toFixed(3)}
                              </td>
                              <td className="p-2">
                                {d.detectedRowIndex != null &&
                                d.detectedRowIndex > 0
                                  ? d.detectedRowIndex
                                  : t("Unavailable")}{" "}
                                / {valueOrUnavailable(d.detectedOrderIndex)}
                              </td>
                              <td className="p-2">
                                {t(d.complianceStatus || "Unavailable")}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>

              <div className="space-y-4">
                <div className="lt-card p-6">
                  <SectionLabel className="mb-4">
                    {blockComparison
                      ? t("Block Compliance")
                      : legacyComparison
                        ? t("Legacy Quantity / Presence")
                        : t("Compliance")}
                  </SectionLabel>
                  <p className="text-center text-6xl font-semibold text-lt-text">
                    {blockComparison?.blockComplianceScore != null ? (
                      `${blockComparison.blockComplianceScore.toFixed(1)}%`
                    ) : legacyComparison &&
                      session.totalComplianceScore != null ? (
                      `${session.totalComplianceScore.toFixed(1)}%`
                    ) : (
                      <span className="text-2xl">{t("Unavailable")}</span>
                    )}
                  </p>
                  {blockComparison && (
                    <p className="mt-2 text-center text-xs font-semibold uppercase tracking-wider text-lt-muted">
                      {blockComparison.blockComplianceStatus ||
                        t("Status unavailable")}
                    </p>
                  )}
                  <p className="mt-3 text-sm text-lt-muted">
                    {t("Quantity coverage:")}{" "}
                    {percentOrUnavailable(compliance?.quantityScore)}
                  </p>
                  <p className="mt-3 text-sm text-lt-muted">
                    {t("Recognized objects:")}{" "}
                    {session.recognitionScore == null
                      ? t("Unavailable")
                      : `${session.recognitionScore.toFixed(1)}%`}
                  </p>
                  <p className="mt-3 text-sm text-lt-muted">
                    {blockComparison
                      ? t(
                          "Block compliance is the persisted correct/evaluable expected-block score. Quantity coverage is supplementary.",
                        )
                      : t(
                          "This historical result reports quantity/presence only and is not labeled as block compliance.",
                        )}
                  </p>
                  {(
                    compliance?.evaluationLimitations ??
                    compliance?.limitations ??
                    []
                  ).map((limitation, index) => (
                    <p
                      key={index}
                      className="mt-3 rounded-lg bg-amber-50 p-2 text-xs text-amber-900"
                    >
                      {limitation}
                    </p>
                  ))}
                </div>

                <div className="lt-card p-5">
                  <SectionLabel className="mb-4">
                    {blockComparison ? t("Block Summary") : t("Reported KPIs")}
                  </SectionLabel>
                  <p className="text-sm text-lt-muted mb-4">
                    {t("Detected: ")}
                    {detections.length}
                  </p>
                  {blockComparison ? (
                    <div className="grid grid-cols-2 gap-2 text-sm text-lt-muted">
                      <p>
                        {t("Expected:")}{" "}
                        {valueOrUnavailable(
                          blockComparison.totalExpectedBlocks,
                        )}
                      </p>
                      <p>
                        {t("Evaluatable:")}{" "}
                        {valueOrUnavailable(
                          blockComparison.totalEvaluatableExpectedBlocks,
                        )}
                      </p>
                      <p className="text-emerald-700">
                        {t("Correct:")}{" "}
                        {valueOrUnavailable(blockComparison.correctBlocks)}
                      </p>
                      <p className="text-red-700">
                        {t("Missing:")}{" "}
                        {valueOrUnavailable(blockComparison.missingBlocks)}
                      </p>
                      <p className="text-amber-700">
                        {t("Misplaced:")}{" "}
                        {valueOrUnavailable(blockComparison.misplacedBlocks)}
                      </p>
                      <p className="text-violet-700">
                        {t("Extra: ")}
                        {valueOrUnavailable(blockComparison.extraBlocks)}
                      </p>
                      <p className="text-sky-700">
                        {t("Ambiguous:")}{" "}
                        {valueOrUnavailable(blockComparison.ambiguousBlocks)}
                      </p>
                      <p>
                        {t("Unevaluable:")}{" "}
                        {valueOrUnavailable(blockComparison.unevaluableBlocks)}
                      </p>
                      <p>
                        {t("Unknown objects:")}{" "}
                        {valueOrUnavailable(blockComparison.unknownObjects)}
                      </p>
                      <p>
                        {t("Observed blocks:")}{" "}
                        {valueOrUnavailable(
                          blockComparison.totalObservedBlocks,
                        )}
                      </p>
                    </div>
                  ) : (
                    <>
                      <p className="text-sm text-lt-muted">
                        {t("Missing products:")}{" "}
                        {valueOrUnavailable(
                          legacyComparison?.missingProductCount,
                        )}
                      </p>
                      <p className="text-sm text-lt-muted">
                        {t("Missing units:")}{" "}
                        {valueOrUnavailable(legacyComparison?.missingUnits)}
                      </p>
                      <p className="text-sm text-lt-muted">
                        {t("Extra units:")}{" "}
                        {valueOrUnavailable(legacyComparison?.extraUnits)}
                      </p>
                      <p className="text-sm text-lt-muted">
                        {t("Misplaced:")}{" "}
                        {valueOrUnavailable(legacyComparison?.misplacedCount)}
                      </p>
                      <p className="text-sm text-lt-muted">
                        {t("Unknown:")}{" "}
                        {valueOrUnavailable(legacyComparison?.unknownCount)}
                      </p>
                    </>
                  )}
                  {(compliance ? (session.sessionKpiResults ?? []) : []).map(
                    (kpi, index) => (
                      <div
                        key={index}
                        className="border-t border-lt-border py-3 text-sm text-lt-muted"
                      >
                        <p>
                          {kpi.kpiType}: {valueOrUnavailable(kpi.score)}
                        </p>
                        <p>
                          {t("Reported violations:")}{" "}
                          {valueOrUnavailable(kpi.violationCount)}
                        </p>
                        {(kpi.violationDetail ?? []).map(
                          (issue, issueIndex) => (
                            <p key={issueIndex} className="mt-2">
                              {issue.issueType}: {issue.issueDescription}
                            </p>
                          ),
                        )}
                      </div>
                    ),
                  )}
                  {(!compliance || !session.sessionKpiResults?.length) && (
                    <p className="mt-3 text-sm text-lt-muted">
                      {t("No additional authoritative KPI records returned.")}
                    </p>
                  )}
                </div>

                {selected && (
                  <div className="lt-card p-5">
                    <div className="flex justify-between mb-4">
                      <SectionLabel>{t("Product Detail")}</SectionLabel>
                      <Button
                        onClick={() => setSelectedDetection(null)}
                        className="text-xs text-lt-muted"
                      >
                        {t("Close")}
                      </Button>
                    </div>
                    <p className="text-lt-text">
                      {nameFor(selected.productID)}
                    </p>
                    <p className="text-xs text-lt-muted mt-2">
                      {t("Detection confidence")}:{" "}
                      {percentOrUnavailable(
                        selected.confidenceScore == null
                          ? null
                          : selected.confidenceScore * 100,
                      )}
                    </p>
                    <p className="text-xs text-lt-muted mt-2">
                      {t("Similarity")}:{" "}
                      {selected.recognitionSimilarity == null
                        ? t("Unavailable")
                        : selected.recognitionSimilarity.toFixed(3)}
                    </p>
                    <p className="text-xs text-lt-muted mt-2">
                      {t("Product ID: ")}
                      {selected.productID || t("Not provided")}
                    </p>
                    <p className="text-xs text-lt-muted mt-2">
                      {t("Object ID: ")}
                      {selected.objectID}
                    </p>
                    {issuesFor(selected.objectID).map((issue, index) => (
                      <p key={index} className="text-sm text-lt-muted mt-3">
                        {issue.issueType}: {issue.issueDescription}
                      </p>
                    ))}
                  </div>
                )}

                {metadataError && (
                  <Alert className="text-sm text-red-600">
                    {metadataError}
                  </Alert>
                )}
                <p className="text-xs text-lt-muted">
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
                </p>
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
