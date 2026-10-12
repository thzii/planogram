import React, { useEffect, useRef, useState } from 'react';
import { ArrowLeft, ChevronDown, Upload } from 'lucide-react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyzeShelf, saveSessionInput } from '../api/inspections';
import type { AnalysisInput } from '../api/inspections';
import { fetchPlanograms } from '../api/planograms';
import type { PlanogramResponse } from '../api/planograms';
import { uploadMedia } from '../api/media';
import { fetchStores } from '../api/stores';
import type { StoreResponse } from '../api/stores';
import { apiErrorCode, apiErrorMessage, logApiError } from '../api/errors';

const MAX_INSPECTION_IMAGE_BYTES = 1024 * 1024;
const SUPPORTED_IMAGE_TYPES = new Set(['image/jpeg', 'image/png', 'image/gif', 'image/bmp']);

const currentLocalDate = () => {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
};

const isCurrentlyEffective = (planogram: PlanogramResponse, today: string) =>
  planogram.status === 'ACTIVE' &&
  Boolean(planogram.validFrom) &&
  planogram.validFrom! <= today &&
  (!planogram.validTo || planogram.validTo >= today);

const Analyze: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const requestedPlanogram = searchParams.get('planogramId');
  const fileInputRef = useRef<HTMLInputElement>(null);
  const submitLock = useRef(false);

  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [planograms, setPlanograms] = useState<PlanogramResponse[]>([]);
  const [selectedStoreId, setSelectedStoreId] = useState('');
  const [selectedPlanogramId, setSelectedPlanogramId] = useState('');
  const [loadingOptions, setLoadingOptions] = useState(true);
  const [optionsError, setOptionsError] = useState<string | null>(null);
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
          fetchPlanograms(controller.signal, { status: 'ACTIVE' }),
        ]);
        if (controller.signal.aborted) return;
        const today = currentLocalDate();
        const activeStores = storeData.filter(store => store.isActive === true);
        const activeStoreIds = new Set(activeStores.map(store => store.storeId));
        const eligiblePlanograms = planogramData.filter(planogram =>
          activeStoreIds.has(planogram.storeId) && isCurrentlyEffective(planogram, today));
        setStores(activeStores);
        setPlanograms(eligiblePlanograms);
        setOptionsError(null);

        const requested = eligiblePlanograms.find(item => item.planogramId === requestedPlanogram);
        const firstStoreId = requested?.storeId || activeStores[0]?.storeId || '';
        const firstPlanogramId = requested?.planogramId ||
          eligiblePlanograms.find(item => item.storeId === firstStoreId)?.planogramId || '';
        setSelectedStoreId(firstStoreId);
        setSelectedPlanogramId(firstPlanogramId);
        if (requestedPlanogram && !requested) {
          setOptionsError('The selected Planogram is inactive, outside its validity period, or unavailable.');
        }
      } catch (error) {
        if (!controller.signal.aborted) {
          setStores([]);
          setPlanograms([]);
          setSelectedStoreId('');
          setSelectedPlanogramId('');
          setOptionsError(apiErrorMessage(error, 'Failed to load inspection options.'));
        }
      } finally {
        if (!controller.signal.aborted) setLoadingOptions(false);
      }
    };
    void loadOptions();
    return () => controller.abort();
  }, [requestedPlanogram]);

  useEffect(() => () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
  }, [previewUrl]);

  const storePlanograms = planograms.filter(item => item.storeId === selectedStoreId);
  const selected = planograms.find(item => item.planogramId === selectedPlanogramId);

  const selectStore = (storeId: string) => {
    setSelectedStoreId(storeId);
    const nextPlanogram = planograms.find(item => item.storeId === storeId)?.planogramId || '';
    setSelectedPlanogramId(nextPlanogram);
    setOptionsError(null);
    setSearchParams(nextPlanogram ? { planogramId: nextPlanogram } : {});
  };

  const selectPlanogram = (planogramId: string) => {
    setSelectedPlanogramId(planogramId);
    setOptionsError(null);
    setSearchParams(planogramId ? { planogramId } : {});
  };

  const clearFile = () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    setPreviewUrl(null);
    setUploadedFile(null);
    setUploadedMediaUrl(null);
    setFileError(null);
    setSubmitError(null);
    if (fileInputRef.current) fileInputRef.current.value = '';
  };

  const handleFileSelect = (file: File) => {
    setFileError(null);
    setSubmitError(null);
    if (!SUPPORTED_IMAGE_TYPES.has(file.type)) {
      setFileError('Choose a JPEG, PNG, GIF, or BMP image.');
      return;
    }
    if (file.size <= 0) {
      setFileError('The selected image is empty.');
      return;
    }
    if (file.size > MAX_INSPECTION_IMAGE_BYTES) {
      setFileError('The image must be 1 MiB or smaller.');
      return;
    }
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    setUploadedFile(file);
    setUploadedMediaUrl(null);
    setPreviewUrl(URL.createObjectURL(file));
  };

  const handleAnalyze = async () => {
    if (submitLock.current || isSubmitting) return;
    if (!selectedStoreId || !selected) {
      setSubmitError('Select an active Store and an eligible Planogram.');
      return;
    }
    if (!uploadedFile) {
      setSubmitError('Select a shelf image before starting the Inspection.');
      return;
    }

    submitLock.current = true;
    setIsSubmitting(true);
    setSubmitError(null);
    try {
      const mediaUrl = uploadedMediaUrl || await uploadMedia(uploadedFile, 'INSPECTION_IMAGE');
      setUploadedMediaUrl(mediaUrl);
      const response = await analyzeShelf({
        planogramId: selected.planogramId,
        storeId: selectedStoreId,
        originalImageUrl: mediaUrl,
      });
      if (!response.sessionId || response.status !== 'PENDING') {
        throw new Error('The server did not confirm a pending Inspection session.');
      }
      const input: AnalysisInput = {
        planogramId: selected.planogramId,
        storeId: selectedStoreId,
        imageUrl: mediaUrl,
        sessionId: response.sessionId,
      };
      localStorage.setItem('analysisData', JSON.stringify(input));
      saveSessionInput(response.sessionId, input);
      navigate(`/processing/${encodeURIComponent(response.sessionId)}`);
    } catch (error) {
      logApiError('Inspection creation failed', error);
      const code = apiErrorCode(error);
      setSubmitError(code === 'PLANOGRAM_NOT_ACTIVE'
        ? 'This Planogram is no longer active or within its validity period. Reload the page and choose another one.'
        : apiErrorMessage(error, 'Failed to create the Inspection. Your selected image is still available to retry.'));
    } finally {
      submitLock.current = false;
      setIsSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          <button onClick={() => navigate('/overview')} className="mb-6 flex items-center gap-2 text-lt-muted hover:text-lt-text text-sm font-medium">
            <ArrowLeft className="w-4 h-4" /> Back to Overview
          </button>
          <SectionLabel className="mb-4">Inspection</SectionLabel>
          <h1 className="font-space text-3xl sm:text-5xl font-semibold text-lt-text">Analyze a shelf.</h1>
          <p className="mt-4 mb-10 text-lt-muted max-w-xl">Select an active Store and a currently effective Planogram, then upload one shelf image.</p>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="lt-card overflow-hidden">
              <div className="px-5 py-4 border-b border-lt-border text-[10px] tracking-[0.2em] text-lt-dim uppercase">Shelf image</div>
              <div className="p-6">
                <input ref={fileInputRef} type="file" accept="image/jpeg,image/png,image/gif,image/bmp" className="hidden"
                  onChange={event => { const file = event.target.files?.[0]; if (file) handleFileSelect(file); }} />
                {previewUrl ? <div className="relative aspect-video rounded-xl overflow-hidden bg-lt-elevated">
                  <img src={previewUrl} alt="Selected shelf preview" className="w-full h-full object-contain" />
                  <button type="button" disabled={isSubmitting} onClick={clearFile}
                    className="absolute top-3 right-3 bg-white/90 text-lt-text text-xs px-3 py-1.5 rounded-full disabled:opacity-50">Remove</button>
                </div> : <button type="button" disabled={isSubmitting}
                  onDragOver={event => { event.preventDefault(); setIsDragging(true); }}
                  onDragLeave={event => { event.preventDefault(); setIsDragging(false); }}
                  onDrop={event => { event.preventDefault(); setIsDragging(false); const file = event.dataTransfer.files?.[0]; if (file) handleFileSelect(file); }}
                  onClick={() => fileInputRef.current?.click()}
                  className={`w-full border-2 border-dashed rounded-xl p-12 flex flex-col items-center gap-4 ${isDragging ? 'border-[#e8702a] bg-[#e8702a]/5' : 'border-lt-border-strong hover:border-[#e8702a]/40'}`}>
                  <Upload className="w-8 h-8 text-lt-dim" />
                  <span className="text-sm text-lt-muted">Drop an image here or choose a file</span>
                  <span className="text-xs text-lt-dim">JPEG, PNG, GIF, or BMP · maximum 1 MiB</span>
                </button>}
                {uploadedFile && <p className="mt-3 text-xs text-lt-muted">{uploadedFile.name} · {(uploadedFile.size / 1024).toFixed(1)} KiB</p>}
                {fileError && <p role="alert" className="mt-3 text-sm text-red-600">{fileError}</p>}
              </div>
            </div>

            <div className="space-y-4">
              <div className="lt-card p-5 space-y-4">
                <label className="block text-sm text-lt-muted">Store
                  <span className="relative mt-1 block"><select value={selectedStoreId} disabled={loadingOptions || isSubmitting}
                    onChange={event => selectStore(event.target.value)} className="w-full bg-lt-elevated border border-lt-border rounded-xl px-4 py-3 text-lt-text appearance-none">
                    <option value="">Select a Store</option>
                    {stores.map(store => <option key={store.storeId} value={store.storeId}>{store.storeName || store.storeCode || store.storeId}</option>)}
                  </select><ChevronDown className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-lt-dim pointer-events-none" /></span>
                </label>
                <label className="block text-sm text-lt-muted">Planogram
                  <span className="relative mt-1 block"><select value={selectedPlanogramId} disabled={loadingOptions || isSubmitting || !selectedStoreId}
                    onChange={event => selectPlanogram(event.target.value)} className="w-full bg-lt-elevated border border-lt-border rounded-xl px-4 py-3 text-lt-text appearance-none">
                    <option value="">Select an eligible Planogram</option>
                    {storePlanograms.map(planogram => <option key={planogram.planogramId} value={planogram.planogramId}>{planogram.name} — {planogram.zoneName || 'Zone not provided'}</option>)}
                  </select><ChevronDown className="absolute right-4 top-1/2 -translate-y-1/2 w-4 h-4 text-lt-dim pointer-events-none" /></span>
                </label>
                {loadingOptions && <p className="text-sm text-lt-muted">Loading Stores and Planograms...</p>}
                {!loadingOptions && optionsError && <p role="alert" className="text-sm text-red-600">{optionsError}</p>}
                {!loadingOptions && !optionsError && stores.length === 0 && <p className="text-sm text-lt-muted">No active accessible Stores are available.</p>}
                {!loadingOptions && selectedStoreId && storePlanograms.length === 0 && <p className="text-sm text-lt-muted">This Store has no active Planogram within its validity period.</p>}
                {selected && <div className="rounded-xl border border-lt-border bg-lt-elevated p-4 text-sm text-lt-muted">
                  <p><span className="text-lt-text font-medium">{selected.code}</span> · {selected.zoneName || selected.zoneCode || 'Zone not provided'}</p>
                  <p className="mt-2">Effective {selected.validFrom}{selected.validTo ? ` through ${selected.validTo}` : ' with no end date'}</p>
                </div>}
              </div>

              <button type="button" onClick={() => void handleAnalyze()}
                disabled={!uploadedFile || !selected || !selectedStoreId || isSubmitting || loadingOptions}
                className="w-full bg-[#e8702a] hover:bg-[#d2611f] disabled:bg-lt-elevated disabled:text-lt-dim disabled:cursor-not-allowed text-white text-sm font-medium px-6 py-3 rounded-full flex justify-center">
                {isSubmitting ? (uploadedMediaUrl ? 'Creating Inspection...' : 'Uploading image...') : 'Start Inspection'}
              </button>
              {submitError && <div className="lt-card p-4"><p role="alert" className="text-sm text-red-600">{submitError}</p><p className="mt-2 text-xs text-lt-muted">If the connection dropped while creating the session, check History before retrying. The backend does not yet support an idempotency key for ambiguous responses.</p></div>}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Analyze;
