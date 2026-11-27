import { ChevronDown, Upload } from "lucide-react";
import React, { useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { apiErrorCode, apiErrorMessage, logApiError } from "../api/errors";
import type { AnalysisInput } from "../api/inspections";
import { analyzeShelf, saveSessionInput } from "../api/inspections";
import { uploadMedia } from "../api/media";
import type { PlanogramResponse } from "../api/planograms";
import { fetchPlanograms } from "../api/planograms";
import type { StoreResponse } from "../api/stores";
import { fetchStores } from "../api/stores";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";

const MAX_INSPECTION_IMAGE_BYTES = 20 * 1024 * 1024;
const SUPPORTED_IMAGE_TYPES = new Set([
  "image/jpeg",
  "image/png",
  "image/gif",
  "image/bmp",
]);

const currentLocalDate = () => {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${now.getFullYear()}-${month}-${day}`;
};

const isCurrentlyEffective = (planogram: PlanogramResponse, today: string) =>
  planogram.status === "ACTIVE" &&
  Boolean(planogram.validFrom) &&
  planogram.validFrom! <= today &&
  (!planogram.validTo || planogram.validTo >= today);

const Analyze: React.FC = () => {
  useI18n();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const requestedPlanogram = searchParams.get("planogramId");
  const fileInputRef = useRef<HTMLInputElement>(null);
  const submitLock = useRef(false);

  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [planograms, setPlanograms] = useState<PlanogramResponse[]>([]);
  const [selectedStoreId, setSelectedStoreId] = useState("");
  const [selectedPlanogramId, setSelectedPlanogramId] = useState("");
  const [loadingOptions, setLoadingOptions] = useState(true);
  const [optionsError, setOptionsError] = useState<string | null>(null);
  const [fullShelfConfirmed, setFullShelfConfirmed] = useState(false);
  const [emptyShelfConfirmed, setEmptyShelfConfirmed] = useState(false);
  const [uploadedFile, setUploadedFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [uploadedMediaUrl, setUploadedMediaUrl] = useState<string | null>(null);
  const [fileError, setFileError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    const loadOptions = async () => {
      try {
        const [storeData, planogramData] = await Promise.all([
          fetchStores(controller.signal),
          fetchPlanograms(controller.signal, { status: "ACTIVE" }),
        ]);
        if (controller.signal.aborted) return;
        const today = currentLocalDate();
        const activeStores = storeData.filter(
          (store) => store.isActive === true,
        );
        const activeStoreIds = new Set(
          activeStores.map((store) => store.storeId),
        );
        const eligiblePlanograms = planogramData.filter(
          (planogram) =>
            activeStoreIds.has(planogram.storeId) &&
            isCurrentlyEffective(planogram, today),
        );
        setStores(activeStores);
        setPlanograms(eligiblePlanograms);
        setOptionsError(null);

        const requested = eligiblePlanograms.find(
          (item) => item.planogramId === requestedPlanogram,
        );
        const firstStoreId =
          requested?.storeId || activeStores[0]?.storeId || "";
        const firstPlanogramId =
          requested?.planogramId ||
          eligiblePlanograms.find((item) => item.storeId === firstStoreId)
            ?.planogramId ||
          "";
        setSelectedStoreId(firstStoreId);
        setSelectedPlanogramId(firstPlanogramId);
        if (requestedPlanogram && !requested) {
          setOptionsError(
            t(
              "The selected Planogram is inactive, outside its validity period, or unavailable.",
            ),
          );
        }
      } catch (error) {
        if (!controller.signal.aborted) {
          setStores([]);
          setPlanograms([]);
          setSelectedStoreId("");
          setSelectedPlanogramId("");
          setOptionsError(
            apiErrorMessage(error, t("Failed to load inspection options.")),
          );
        }
      } finally {
        if (!controller.signal.aborted) setLoadingOptions(false);
      }
    };
    void loadOptions();
    return () => controller.abort();
  }, [requestedPlanogram]);

  useEffect(
    () => () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    },
    [previewUrl],
  );

  const storePlanograms = planograms.filter(
    (item) => item.storeId === selectedStoreId,
  );
  const selected = planograms.find(
    (item) => item.planogramId === selectedPlanogramId,
  );

  const selectStore = (storeId: string) => {
    setFullShelfConfirmed(false);
    setEmptyShelfConfirmed(false);
    setSelectedStoreId(storeId);
    const nextPlanogram =
      planograms.find((item) => item.storeId === storeId)?.planogramId || "";
    setSelectedPlanogramId(nextPlanogram);
    setOptionsError(null);
    setSearchParams(nextPlanogram ? { planogramId: nextPlanogram } : {});
  };

  const selectPlanogram = (planogramId: string) => {
    setFullShelfConfirmed(false);
    setEmptyShelfConfirmed(false);
    setSelectedPlanogramId(planogramId);
    setOptionsError(null);
    setSearchParams(planogramId ? { planogramId } : {});
  };

  const clearFile = () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    setPreviewUrl(null);
    setFullShelfConfirmed(false);
    setEmptyShelfConfirmed(false);
    setUploadedFile(null);
    setUploadedMediaUrl(null);
    setFileError(null);
    setSubmitError(null);
    if (fileInputRef.current) fileInputRef.current.value = "";
  };

  const handleFileSelect = (file: File) => {
    setFileError(null);
    setSubmitError(null);
    if (!SUPPORTED_IMAGE_TYPES.has(file.type)) {
      setFileError(t("Choose a JPEG, PNG, GIF, or BMP image."));
      return;
    }
    if (file.size <= 0) {
      setFileError(t("The selected image is empty."));
      return;
    }
    if (file.size > MAX_INSPECTION_IMAGE_BYTES) {
      setFileError(t("The image must be 20 MiB or smaller."));
      return;
    }
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    setFullShelfConfirmed(false);
    setEmptyShelfConfirmed(false);
    setUploadedFile(file);
    setUploadedMediaUrl(null);
    setPreviewUrl(URL.createObjectURL(file));
  };

  const handleAnalyze = async () => {
    if (submitLock.current || isSubmitting) return;
    if (!selectedStoreId || !selected) {
      setSubmitError(t("Select an active Store and an eligible Planogram."));
      return;
    }
    if (!uploadedFile) {
      setSubmitError(t("Select a shelf image before starting the Inspection."));
      return;
    }

    submitLock.current = true;
    setIsSubmitting(true);
    setSubmitError(null);
    try {
      const mediaUrl =
        uploadedMediaUrl ||
        (await uploadMedia(uploadedFile, "INSPECTION_IMAGE"));
      setUploadedMediaUrl(mediaUrl);
      const response = await analyzeShelf({
        planogramId: selected.planogramId,
        storeId: selectedStoreId,
        originalImageUrl: mediaUrl,
        fullShelfConfirmed,
        emptyShelfConfirmed,
      });
      if (!response.sessionId || response.status !== "PENDING") {
        throw new Error(
          t("The server did not confirm a pending Inspection session."),
        );
      }
      const input: AnalysisInput = {
        planogramId: selected.planogramId,
        storeId: selectedStoreId,
        imageUrl: mediaUrl,
        sessionId: response.sessionId,
      };
      localStorage.setItem("analysisData", JSON.stringify(input));
      saveSessionInput(response.sessionId, input);
      navigate(`/processing/${encodeURIComponent(response.sessionId)}`);
    } catch (error) {
      logApiError("Inspection creation failed", error);
      const code = apiErrorCode(error);
      setSubmitError(
        code === "PLANOGRAM_NOT_ACTIVE"
          ? t(
              "This Planogram is no longer active or within its validity period. Reload the page and choose another one.",
            )
          : apiErrorMessage(
              error,
              t(
                "Failed to create the Inspection. Your selected image is still available to retry.",
              ),
            ),
      );
    } finally {
      submitLock.current = false;
      setIsSubmitting(false);
    }
  };

  return (
    <div className="page-analyze min-h-[60vh] bg-lt-bg ">
      <div className="pt-8 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          <h1 className="mb-8 font-space text-3xl sm:text-3xl font-semibold text-lt-text">
            {t("Analyze a shelf.")}
          </h1>

          <ol
            className="inspection-steps"
            aria-label={t("Inspection workflow")}
          >
            <li>
              <span>01</span>
              {t("Capture the shelf")}
            </li>
            <li>
              <span>02</span>
              {t("Choose the context")}
            </li>
            <li>
              <span>03</span>
              {t("Run inspection")}
            </li>
          </ol>
          <div className="inspection-composition">
            <div className="capture-panel">
              <div className="px-5 py-4 border-b border-lt-border text-[10px] tracking-[0.2em] text-lt-dim uppercase">
                {t("Shelf image")}
              </div>
              <div className="p-6">
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/gif,image/bmp"
                  className="hidden"
                  onChange={(event) => {
                    const file = event.target.files?.[0];
                    if (file) handleFileSelect(file);
                  }}
                />
                {previewUrl ? (
                  <div className="relative aspect-video rounded-xl overflow-hidden bg-lt-elevated">
                    <img
                      src={previewUrl}
                      alt={t("Selected shelf preview")}
                      className="w-full h-full object-contain"
                    />
                    <Button
                      type="button"
                      disabled={isSubmitting}
                      onClick={clearFile}
                      className="absolute top-3 right-3 bg-white/90 text-lt-text text-xs px-3 py-1.5 rounded-full disabled:opacity-50"
                    >
                      {t("Remove")}
                    </Button>
                  </div>
                ) : (
                  <Button
                    type="button"
                    disabled={isSubmitting}
                    onDragOver={(event) => {
                      event.preventDefault();
                      setIsDragging(true);
                    }}
                    onDragLeave={(event) => {
                      event.preventDefault();
                      setIsDragging(false);
                    }}
                    onDrop={(event) => {
                      event.preventDefault();
                      setIsDragging(false);
                      const file = event.dataTransfer.files?.[0];
                      if (file) handleFileSelect(file);
                    }}
                    onClick={() => fileInputRef.current?.click()}
                    className={`capture-dropzone w-full flex flex-col items-center gap-4 ${isDragging ? "border-brand bg-brand/5" : "border-lt-border-strong hover:border-brand/40"}`}
                  >
                    <Upload className="w-8 h-8 text-lt-dim" />
                    <span className="text-sm text-lt-muted">
                      {t("Drop an image here or choose a file")}
                    </span>
                    <span className="text-xs text-lt-dim">
                      {t("JPEG, PNG, GIF, or BMP · maximum 20 MiB")}
                    </span>
                  </Button>
                )}
                {uploadedFile && (
                  <p className="mt-3 text-xs text-lt-muted">
                    {uploadedFile.name} ·{" "}
                    {(uploadedFile.size / 1024).toFixed(1)} {t("KiB")}
                  </p>
                )}
                {uploadedFile && (
                  <div className="mt-4 space-y-3 text-sm text-lt-muted">
                    <label className="flex items-start gap-2">
                      <input
                        type="checkbox"
                        disabled={isSubmitting}
                        checked={fullShelfConfirmed}
                        onChange={(e) => {
                          setFullShelfConfirmed(e.target.checked);
                          if (!e.target.checked) setEmptyShelfConfirmed(false);
                        }}
                      />
                      {t(
                        "Full shelf shown; all products are clear and unobstructed.",
                      )}
                    </label>
                    {fullShelfConfirmed && (
                      <label className="flex items-start gap-2">
                        <input
                          type="checkbox"
                          disabled={isSubmitting}
                          checked={emptyShelfConfirmed}
                          onChange={(e) =>
                            setEmptyShelfConfirmed(e.target.checked)
                          }
                        />
                        {t(
                          "The complete shelf is visibly empty (only confirm if there are no products).",
                        )}
                      </label>
                    )}
                    {!fullShelfConfirmed && (
                      <p className="text-xs">
                        {t("Confirm to enable full-shelf scoring.")}
                      </p>
                    )}
                  </div>
                )}
                {fileError && (
                  <Alert className="mt-3 text-sm text-red-600">
                    {fileError}
                  </Alert>
                )}
              </div>
            </div>

            <div className="space-y-4">
              <div className="inspection-context space-y-5">
                <label className="block text-sm text-lt-muted">
                  {t("Store")}
                  <span className="relative mt-1 block">
                    <select
                      value={selectedStoreId}
                      disabled={loadingOptions || isSubmitting}
                      onChange={(event) => selectStore(event.target.value)}
                      className="w-full bg-lt-elevated border border-lt-border rounded-xl px-4 py-3 text-lt-text appearance-none"
                    >
                      <option value="">{t("Select a Store")}</option>
                      {stores.map((store) => (
                        <option key={store.storeId} value={store.storeId}>
                          {store.storeName || store.storeCode || store.storeId}
                        </option>
                      ))}
                    </select>
                    <ChevronDown className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-lt-dim pointer-events-none" />
                  </span>
                </label>
                <label className="block text-sm text-lt-muted">
                  {t("Planogram")}
                  <span className="relative mt-1 block">
                    <select
                      value={selectedPlanogramId}
                      disabled={
                        loadingOptions || isSubmitting || !selectedStoreId
                      }
                      onChange={(event) => selectPlanogram(event.target.value)}
                      className="w-full bg-lt-elevated border border-lt-border rounded-xl px-4 py-3 text-lt-text appearance-none"
                    >
                      <option value="">
                        {t("Select an eligible Planogram")}
                      </option>
                      {storePlanograms.map((planogram) => (
                        <option
                          key={planogram.planogramId}
                          value={planogram.planogramId}
                        >
                          {planogram.name} —{" "}
                          {planogram.zoneName || t("Zone not provided")}
                        </option>
                      ))}
                    </select>
                    <ChevronDown className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-lt-dim pointer-events-none" />
                  </span>
                </label>
                {loadingOptions && (
                  <p className="text-sm text-lt-muted">
                    {t("Loading Stores and Planograms...")}
                  </p>
                )}
                {!loadingOptions && optionsError && (
                  <Alert className="text-sm text-red-600">{optionsError}</Alert>
                )}
                {!loadingOptions && !optionsError && stores.length === 0 && (
                  <p className="text-sm text-lt-muted">
                    {t("No active stores.")}
                  </p>
                )}
                {!loadingOptions &&
                  selectedStoreId &&
                  storePlanograms.length === 0 && (
                    <p className="text-sm text-lt-muted">
                      {t("No valid active planogram.")}
                    </p>
                  )}
              </div>

              <Button
                type="button"
                onClick={() => void handleAnalyze()}
                disabled={
                  !uploadedFile ||
                  !selected ||
                  !selectedStoreId ||
                  isSubmitting ||
                  loadingOptions
                }
                className="w-full bg-brand hover:bg-brand-hover disabled:bg-lt-elevated disabled:text-lt-dim disabled:cursor-not-allowed text-white text-sm font-medium px-6 py-3 rounded-full flex justify-center"
              >
                {isSubmitting
                  ? uploadedMediaUrl
                    ? t("Creating Inspection...")
                    : t("Uploading image...")
                  : t("Start Inspection")}
              </Button>
              {submitError && (
                <div className="lt-card p-4">
                  <Alert className="text-sm text-red-600">{submitError}</Alert>
                  <p className="mt-2 text-xs text-lt-muted">
                    {t("Check History before retrying.")}
                  </p>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Analyze;
