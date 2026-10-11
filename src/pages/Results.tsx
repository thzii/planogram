import React, { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import BlockComplianceView from '../components/BlockComplianceView';
import { getSessionStatus, readSessionInput } from '../api/inspections';
import type { AnalysisInput, SessionResultResponse } from '../api/inspections';
import { fetchPlanogram } from '../api/planograms';
import type { PlanogramResponse } from '../api/planograms';
import { fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { fetchStores } from '../api/stores';
import type { StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';

interface ResultData {
  session: SessionResultResponse;
  submitted: AnalysisInput | null;
}

const blockStatusColor = (status?: string | null) => {
  switch (status) {
    case 'CORRECT': return '#059669';
    case 'MISPLACED': return '#d97706';
    case 'MISSING': return '#dc2626';
    case 'EXTRA': return '#7c3aed';
    case 'AMBIGUOUS': return '#0284c7';
    case 'UNAVAILABLE': return '#71717a';
    case 'UNKNOWN': return '#475569';
    default: return '#e8702a';
  }
};

const Results: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [selectedDetection, setSelectedDetection] = useState<string | null>(null);
  const [selectedObservedBlock, setSelectedObservedBlock] = useState<string | null>(null);
  const [result, setResult] = useState<ResultData | null>(null);
  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [store, setStore] = useState<StoreResponse | null>(null);
  const [metadataError, setMetadataError] = useState<string | null>(null);
  const [imageLoaded, setImageLoaded] = useState(false);
  const [imageError, setImageError] = useState(false);
  const markImageUnavailable = useCallback(() => setImageError(true), []);
  const [loading, setLoading] = useState(true);
  const [loadedId, setLoadedId] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const fetchResult = async () => {
      try {
        if (!id) throw new Error('Missing session ID');
        const session = await getSessionStatus(id, controller.signal);
        if (controller.signal.aborted) return;
        if (session.sessionId !== id) throw new Error('Result session ID does not match the requested session');
        setError(null);
        setPlanogram(null);
        setProducts([]);
        setStore(null);
        setMetadataError(null);
        setSelectedDetection(null);
        setSelectedObservedBlock(null);
        setImageLoaded(false);
        setImageError(false);
        const submitted = readSessionInput(id);
        setResult({ session, submitted });
        if (session.status !== 'COMPLETED') return;

        // Optional metadata must not prevent the authoritative session from displaying.
        // Snapshot-v1 sessions must never be reinterpreted with current catalog metadata.
        if (!session.inspectionSnapshot) void fetchProducts(controller.signal).then(data => {
          if (!controller.signal.aborted) setProducts(data);
        }).catch(err => {
          if (!controller.signal.aborted) setMetadataError(apiErrorMessage(err, 'Product metadata is unavailable.'));
        });
        if (!session.inspectionSnapshot && session.context?.storeID) {
          void fetchStores(controller.signal).then(data => {
            if (!controller.signal.aborted) setStore(data.find(item => item.storeId === session.context?.storeID) ?? null);
          }).catch(err => {
            if (!controller.signal.aborted) setMetadataError(apiErrorMessage(err, 'Store metadata is unavailable.'));
          });
        }
        if (!session.inspectionSnapshot && session.context?.planogramID) {
          void fetchPlanogram(session.context.planogramID, controller.signal).then(data => {
            if (!controller.signal.aborted) setPlanogram(data);
          }).catch(err => {
            if (!controller.signal.aborted) setMetadataError(apiErrorMessage(err, 'Planogram metadata is unavailable.'));
          });
        }
      } catch (err) {
        if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load the requested analysis session.'));
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setLoadedId(id);
        }
      }
    };
    void fetchResult();
    return () => controller.abort();
  }, [id, revision]);

  useEffect(() => {
    if (loadedId !== id || (result?.session.status !== 'PENDING' && result?.session.status !== 'PROCESSING')) return;
    const timer = window.setTimeout(() => setRevision(value => value + 1), 2500);
    return () => window.clearTimeout(timer);
  }, [id, loadedId, result?.session.status]);

  const session = result?.session;
  const detections = session?.detectedObjects ?? [];
  const selected = detections.find(d => d.objectID === selectedDetection);
  const snapshot = session?.inspectionSnapshot;
  const snapshotProducts = snapshot?.products ?? [];
  const nameFor = (productId: string | null) =>
    !productId || productId === 'UNKNOWN' ? 'Unknown product' :
      snapshotProducts.find(p => p.productId === productId)?.productName ||
      session?.complianceResult?.products?.find(p => p.productId === productId)?.productName ||
      products.find(p => p.productId === productId)?.productName ||
      planogram?.products.find(p => p.productId === productId)?.productName || productId;
  const skuFor = (productId: string | null) => !productId ? null :
    snapshotProducts.find(product => product.productId === productId)?.skuCode ||
    products.find(product => product.productId === productId)?.skuCode ||
    planogram?.products.find(product => product.productId === productId)?.skuCode || null;
  const issuesFor = (objectId: string) => (session?.sessionKpiResults ?? []).flatMap(kpi =>
    (kpi.violationDetail ?? []).filter(issue => issue.causedByObjectId === objectId));
  const submitted = result?.submitted;
  const compliance = session?.complianceResult;
  const blockComparison = compliance?.modelVersion === 'block-compliance-v2' ? compliance : null;
  const legacyComparison = compliance?.modelVersion === 'quantity-presence-v1' ? compliance : null;
  const unsupportedComparison = compliance && !blockComparison && !legacyComparison ? compliance : null;
  const observedByObjectId = new Map((blockComparison?.observedBlocks ?? []).flatMap(block =>
    (block.objectIds ?? []).map(objectId => [objectId, block] as const)));
  const imageUrl = session?.mediaAsset?.originalImageUrl;
  const valueOrUnavailable = (value: number | null | undefined) => value == null ? 'Unavailable' : value;
  const percentOrUnavailable = (value: number | null | undefined) => value == null ? 'Unavailable' : `${value.toFixed(1)}%`;
  const refresh = () => {
    setLoading(true);
    setRevision(value => value + 1);
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <div className="pt-24 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          <div className="mb-8">
            <Link to="/overview" className="text-sm text-lt-muted font-medium">← Back to Overview</Link>
            <SectionLabel className="mt-6 mb-4 block">Analysis Result</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text">
              {loadedId === id ? snapshot?.planogramName || planogram?.name || 'Shelf Analysis' : 'Shelf Analysis'}
            </h1>
            <p className="mt-3 text-sm text-lt-muted">
              Session: {id}
              {snapshot?.storeName ? ` · Store: ${snapshot.storeName}` : store?.storeName ? ` · Store: ${store.storeName}` : session?.context?.storeID ? ` · Store: ${session.context.storeID}` : ''}
              {snapshot?.zoneName || snapshot?.zoneCode ? ` · Zone: ${snapshot.zoneName || snapshot.zoneCode}` :
                planogram?.zoneName || planogram?.zoneCode ? ` · Zone: ${planogram.zoneName || planogram.zoneCode}` : ''}
            </p>
          </div>

          {loading || loadedId !== id ? <p className="text-lt-muted">Loading results...</p> : error ? (
            <div className="lt-card p-6">
              <p role="alert" className="text-red-600">{error}</p>
              <button className="mt-4 text-lt-text" onClick={refresh}>Retry</button>
            </div>
          ) : session?.status !== 'COMPLETED' ? (
            <div className="lt-card p-6">
              <p role="status" className="text-lt-text">
                {session?.status === 'FAILED' ? `Analysis failed. ${session.failureReason || 'No failure description provided.'}` :
                  session?.status === 'PENDING' || session?.status === 'PROCESSING' ? 'Analysis is still processing.' :
                    `Session status: ${session?.status || 'Not provided'}`}
              </p>
              <button className="mt-4 text-lt-text" onClick={refresh}>Refresh status</button>
              {submitted && session?.status !== 'FAILED' && <Link to="/processing" className="ml-5 text-lt-text"
                onClick={() => localStorage.setItem('analysisData', JSON.stringify(submitted))}>Resume processing</Link>}
              <Link to="/analyze" className="ml-5 text-lt-text">Analyze another shelf</Link>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
              <div className="lg:col-span-2 space-y-6">
                <div className="lt-card overflow-hidden">
                  <div className="px-5 py-4 border-b border-lt-border flex justify-between text-xs text-lt-muted">
                    <span>Shelf Analysis</span><span>{session.status}</span>
                  </div>
                  {/* Auto height gives the overlay exactly the uncropped image's aspect ratio. */}
                  <div className="relative bg-lt-elevated">
                    {imageUrl && !imageError ? (
                      <MediaImage src={imageUrl} alt="Analyzed shelf" className="block w-full h-auto" onUnavailable={markImageUnavailable}
                        onLoad={() => setImageLoaded(true)}
                        onError={() => { setImageLoaded(false); setImageError(true); }} />
                    ) : (
                      <p className="p-12 text-center text-lt-muted">
                        {imageError ? 'The analyzed image could not be loaded.' : 'Authoritative image unavailable for this session.'}
                      </p>
                    )}
                    {imageLoaded && detections.map(detection => {
                      const observed = observedByObjectId.get(detection.objectID);
                      const status = detection.complianceStatus || observed?.status;
                      const selectedBlock = selectedObservedBlock && observed?.observedBlockId === selectedObservedBlock;
                      const dimmed = selectedObservedBlock && !selectedBlock;
                      return <button key={detection.objectID} type="button"
                        aria-label={`${nameFor(detection.productID)}, ${status || 'status unavailable'}`}
                        onClick={() => {
                          setSelectedDetection(detection.objectID);
                          setSelectedObservedBlock(observed?.observedBlockId ?? null);
                        }}
                        className={`absolute border-2 hover:z-20 focus:z-20 ${selectedBlock ? 'z-10 ring-2 ring-white' : ''}`}
                        style={{ left: `${detection.bboxX}%`, top: `${detection.bboxY}%`,
                          width: `${detection.bboxW}%`, height: `${detection.bboxH}%`,
                          borderColor: blockStatusColor(status), opacity: dimmed ? 0.25 : 1 }}>
                        <span className="absolute -top-5 left-0 max-w-[180px] truncate bg-white/95 text-lt-text text-[9px] whitespace-nowrap px-1 shadow-sm">
                          {nameFor(detection.productID)}
                          {detection.recognitionSimilarity != null ? ` · sim ${detection.recognitionSimilarity.toFixed(2)}` : ''}
                          {detection.detectedRowIndex != null ? ` · row ${detection.detectedRowIndex}` : ''}
                          {observed ? ` · ${observed.observedBlockId}` : ''}
                        </span>
                      </button>;
                    })}
                  </div>
                </div>

                {blockComparison ? <BlockComplianceView comparison={blockComparison} productNameFor={nameFor}
                  skuFor={skuFor} selectedObservedBlockId={selectedObservedBlock}
                  onSelectObservedBlock={blockId => { setSelectedObservedBlock(blockId); setSelectedDetection(null); }} /> : <div className="lt-card p-6">
                  <SectionLabel className="mb-4">Expected vs Actual</SectionLabel>
                  {legacyComparison ? <>
                    <p className="text-sm text-lt-muted mb-4">Quantities use recognized objects. Observed rows and orders describe visible geometry; placement compliance is unavailable.</p>
                    <div className="overflow-x-auto">
                      <table className="w-full text-sm text-left text-lt-muted">
                        <thead><tr>{['Product', 'Expected quantity', 'Recognized quantity', 'Missing', 'Extra', 'Expected row / order', 'Observed rows / orders', 'Position text', 'Quantity / presence status'].map(title => <th key={title} className="p-2">{title}</th>)}</tr></thead>
                        <tbody>{(legacyComparison.products ?? []).map(product => <tr key={product.productId} className="border-t border-lt-border">
                          <td className="p-2">{product.productName || nameFor(product.productId)}</td>
                          <td className="p-2">{valueOrUnavailable(product.expectedQuantity)}</td>
                          <td className="p-2">{product.actualQuantity}</td>
                          <td className="p-2">{valueOrUnavailable(product.missingQuantity)}</td>
                          <td className="p-2">{valueOrUnavailable(product.extraQuantity)}</td>
                          <td className="p-2">{valueOrUnavailable(product.expectedRow)} / {valueOrUnavailable(product.expectedOrder)}</td>
                          <td className="p-2">{product.observedRows?.length ? product.observedRows.join(', ') : 'No recognized objects'} / {product.observedOrders?.length ? product.observedOrders.join(', ') : 'No recognized objects'}</td>
                          <td className="p-2">{product.expectedPosition || 'Unspecified'}</td>
                          <td className="p-2">{product.status}</td>
                        </tr>)}</tbody>
                      </table>
                    </div>
                    {!legacyComparison.products?.length && <p className="text-sm text-lt-muted">No expected or recognized products.</p>}
                  </> : unsupportedComparison ?
                    <p role="status" className="text-sm text-lt-muted">Comparator version “{unsupportedComparison.modelVersion}” is not supported by this Results UI. The persisted result was not recalculated.</p> :
                    <p className="text-sm text-lt-muted">No compliance result was persisted for this completed session.</p>}
                  {planogram && <Link to={`/planograms/${planogram.planogramId}`} className="mt-4 block text-sm text-[#e8702a]">
                    View current planogram expectations
                  </Link>}
                </div>}

                <div className="lt-card p-6">
                  <SectionLabel className="mb-4">Detections</SectionLabel>
                  {detections.length === 0 ? <p className="text-sm text-lt-muted">No detections returned.</p> : (
                    <div className="overflow-x-auto">
                      <table className="w-full text-sm text-left text-lt-muted">
                        <thead><tr><th className="p-2">Product</th><th className="p-2">Detection confidence</th><th className="p-2">Similarity</th><th className="p-2">Observed row / order</th><th className="p-2">Classification</th></tr></thead>
                        <tbody>{detections.map(d => (
                          <tr key={d.objectID} className="border-t border-lt-border">
                            <td className="p-2"><button onClick={() => setSelectedDetection(d.objectID)}>{nameFor(d.productID)}</button></td>
                            <td className="p-2">{d.confidenceScore == null ? 'Unavailable' : `${(d.confidenceScore * 100).toFixed(1)}%`}</td>
                            <td className="p-2">{d.recognitionSimilarity == null ? 'Unavailable' : d.recognitionSimilarity.toFixed(3)}</td>
                            <td className="p-2">{d.detectedRowIndex != null && d.detectedRowIndex > 0 ? d.detectedRowIndex : 'Unavailable'} / {valueOrUnavailable(d.detectedOrderIndex)}</td>
                            <td className="p-2">{d.complianceStatus || 'Unavailable'}</td>
                          </tr>
                        ))}</tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>

              <div className="space-y-4">
                <div className="lt-card p-6">
                  <SectionLabel className="mb-4">{blockComparison ? 'Block Compliance' : legacyComparison ? 'Legacy Quantity / Presence' : 'Compliance'}</SectionLabel>
                  <p className="text-center text-6xl font-semibold text-lt-text">
                    {blockComparison?.blockComplianceScore != null ? `${blockComparison.blockComplianceScore.toFixed(1)}%` :
                      legacyComparison && session.totalComplianceScore != null ? `${session.totalComplianceScore.toFixed(1)}%` :
                        <span className="text-2xl">Unavailable</span>}
                  </p>
                  {blockComparison && <p className="mt-2 text-center text-xs font-semibold uppercase tracking-wider text-lt-muted">{blockComparison.blockComplianceStatus || 'Status unavailable'}</p>}
                  <p className="mt-3 text-sm text-lt-muted">Quantity coverage: {percentOrUnavailable(compliance?.quantityScore)}</p>
                  <p className="mt-3 text-sm text-lt-muted">Recognized objects: {session.recognitionScore == null ? 'Unavailable' : `${session.recognitionScore.toFixed(1)}%`}</p>
                  <p className="mt-3 text-sm text-lt-muted">{blockComparison ?
                    'Block compliance is the persisted correct/evaluable expected-block score. Quantity coverage is supplementary.' :
                    'This historical result reports quantity/presence only and is not labeled as block compliance.'}</p>
                  {(compliance?.evaluationLimitations ?? compliance?.limitations ?? []).map((limitation, index) =>
                    <p key={index} className="mt-3 rounded-lg bg-amber-50 p-2 text-xs text-amber-900">{limitation}</p>)}
                </div>

                <div className="lt-card p-5">
                  <SectionLabel className="mb-4">{blockComparison ? 'Block Summary' : 'Reported KPIs'}</SectionLabel>
                  <p className="text-sm text-lt-muted mb-4">Detected: {detections.length}</p>
                  {blockComparison ? <div className="grid grid-cols-2 gap-2 text-sm text-lt-muted">
                    <p>Expected: {valueOrUnavailable(blockComparison.totalExpectedBlocks)}</p>
                    <p>Evaluatable: {valueOrUnavailable(blockComparison.totalEvaluatableExpectedBlocks)}</p>
                    <p className="text-emerald-700">Correct: {valueOrUnavailable(blockComparison.correctBlocks)}</p>
                    <p className="text-red-700">Missing: {valueOrUnavailable(blockComparison.missingBlocks)}</p>
                    <p className="text-amber-700">Misplaced: {valueOrUnavailable(blockComparison.misplacedBlocks)}</p>
                    <p className="text-violet-700">Extra: {valueOrUnavailable(blockComparison.extraBlocks)}</p>
                    <p className="text-sky-700">Ambiguous: {valueOrUnavailable(blockComparison.ambiguousBlocks)}</p>
                    <p>Unevaluable: {valueOrUnavailable(blockComparison.unevaluableBlocks)}</p>
                    <p>Unknown objects: {valueOrUnavailable(blockComparison.unknownObjects)}</p>
                    <p>Observed blocks: {valueOrUnavailable(blockComparison.totalObservedBlocks)}</p>
                  </div> : <>
                    <p className="text-sm text-lt-muted">Missing products: {valueOrUnavailable(legacyComparison?.missingProductCount)}</p>
                    <p className="text-sm text-lt-muted">Missing units: {valueOrUnavailable(legacyComparison?.missingUnits)}</p>
                    <p className="text-sm text-lt-muted">Extra units: {valueOrUnavailable(legacyComparison?.extraUnits)}</p>
                    <p className="text-sm text-lt-muted">Misplaced: {valueOrUnavailable(legacyComparison?.misplacedCount)}</p>
                    <p className="text-sm text-lt-muted">Unknown: {valueOrUnavailable(legacyComparison?.unknownCount)}</p>
                  </>}
                  {(compliance ? session.sessionKpiResults ?? [] : []).map((kpi, index) => (
                    <div key={index} className="border-t border-lt-border py-3 text-sm text-lt-muted">
                      <p>{kpi.kpiType}: {valueOrUnavailable(kpi.score)}</p>
                      <p>Reported violations: {valueOrUnavailable(kpi.violationCount)}</p>
                      {(kpi.violationDetail ?? []).map((issue, issueIndex) =>
                        <p key={issueIndex} className="mt-2">{issue.issueType}: {issue.issueDescription}</p>)}
                    </div>
                  ))}
                  {(!compliance || !session.sessionKpiResults?.length) && <p className="mt-3 text-sm text-lt-muted">No additional authoritative KPI records returned.</p>}
                </div>

                {selected && <div className="lt-card p-5">
                  <div className="flex justify-between mb-4"><SectionLabel>Product Detail</SectionLabel>
                    <button onClick={() => setSelectedDetection(null)} className="text-xs text-lt-muted">Close</button>
                  </div>
                  <p className="text-lt-text">{nameFor(selected.productID)}</p>
                  <p className="text-xs text-lt-muted mt-2">Product ID: {selected.productID || 'Not provided'}</p>
                  <p className="text-xs text-lt-muted mt-2">Object ID: {selected.objectID}</p>
                  {issuesFor(selected.objectID).map((issue, index) =>
                    <p key={index} className="text-sm text-lt-muted mt-3">{issue.issueType}: {issue.issueDescription}</p>)}
                </div>}

                {metadataError && <p role="alert" className="text-sm text-red-600">{metadataError}</p>}
                <p className="text-xs text-lt-muted">
                  Planogram: {session.context?.planogramID || 'Unavailable'}<br />
                  Store: {session.context?.storeID || 'Unavailable'}<br />
                  Snapshot: {snapshot?.snapshotVersion || 'Legacy session — current metadata fallback may apply'}<br />
                  Snapshot captured: {snapshot?.capturedAt || 'Unavailable'}<br />
                  Created: {session.createdAt || 'Unavailable'}<br />
                  Completed: {session.completedAt || 'Unavailable'}<br />
                  Image: {session.mediaAsset?.imageWidth && session.mediaAsset?.imageHeight ? `${session.mediaAsset.imageWidth} × ${session.mediaAsset.imageHeight}` : 'Dimensions unavailable'}
                </p>
                <Link to="/analyze" className="lt-card lt-card-link block p-4 text-center text-lt-muted text-sm">Analyze Another Shelf</Link>
                <Link to={session.context?.planogramID ? `/planograms/${encodeURIComponent(session.context.planogramID)}` : '/planograms'}
                  className="lt-card lt-card-link block p-4 text-center text-lt-muted text-sm">View Planogram</Link>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default Results;
