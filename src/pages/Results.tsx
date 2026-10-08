import React, { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import MediaImage from '../components/MediaImage';
import SectionLabel from '../components/SectionLabel';
import { getSessionStatus, readSessionInput } from '../api/inspections';
import type { AnalysisInput, SessionResultResponse } from '../api/inspections';
import { fetchPlanogram } from '../api/planograms';
import type { PlanogramResponse } from '../api/planograms';
import { fetchProducts } from '../api/products';
import type { ProductResponse } from '../api/products';
import { apiErrorMessage } from '../api/errors';

interface ResultData {
  session: SessionResultResponse;
  submitted: AnalysisInput | null;
}

const Results: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [selectedDetection, setSelectedDetection] = useState<string | null>(null);
  const [result, setResult] = useState<ResultData | null>(null);
  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [products, setProducts] = useState<ProductResponse[]>([]);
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
        setMetadataError(null);
        setSelectedDetection(null);
        setImageLoaded(false);
        setImageError(false);
        const submitted = readSessionInput(id);
        setResult({ session, submitted });
        if (session.status !== 'COMPLETED') return;

        // Optional metadata must not prevent the authoritative session from displaying.
        void fetchProducts(controller.signal).then(data => {
          if (!controller.signal.aborted) setProducts(data);
        }).catch(err => {
          if (!controller.signal.aborted) setMetadataError(apiErrorMessage(err, 'Product metadata is unavailable.'));
        });
        if (session.context?.planogramID) {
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

  const session = result?.session;
  const detections = session?.detectedObjects ?? [];
  const selected = detections.find(d => d.objectID === selectedDetection);
  const nameFor = (productId: string | null) =>
    !productId || productId === 'UNKNOWN' ? 'Unknown product' :
      products.find(p => p.productId === productId)?.productName ||
      session?.complianceResult?.products.find(p => p.productId === productId)?.productName ||
      planogram?.products.find(p => p.productId === productId)?.productName || productId;
  const issuesFor = (objectId: string) => (session?.sessionKpiResults ?? []).flatMap(kpi =>
    (kpi.violationDetail ?? []).filter(issue => issue.causedByObjectId === objectId));
  const submitted = result?.submitted;
  // Legacy sessions contain recognition-only scores in totalComplianceScore.
  const comparison = session?.complianceResult?.modelVersion === 'quantity-presence-v1' ? session.complianceResult : null;
  const score = comparison ? session?.totalComplianceScore : null;
  const imageUrl = session?.mediaAsset?.originalImageUrl;
  const valueOrUnavailable = (value: number | null | undefined) => value == null ? 'Unavailable' : value;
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
              {loadedId === id ? planogram?.name || 'Shelf Analysis' : 'Shelf Analysis'}
            </h1>
            <p className="mt-3 text-sm text-lt-muted">Session: {id}</p>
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
                    {imageLoaded && detections.map(detection => (
                      <button key={detection.objectID} type="button"
                        aria-label={nameFor(detection.productID)}
                        onClick={() => setSelectedDetection(detection.objectID)}
                        className="absolute border-2 border-[#e8702a] hover:z-10"
                        style={{ left: `${detection.bboxX}%`, top: `${detection.bboxY}%`,
                          width: `${detection.bboxW}%`, height: `${detection.bboxH}%` }}>
                        <span className="absolute -top-5 left-0 bg-white/90 text-lt-text text-[9px] whitespace-nowrap px-1">
                          {nameFor(detection.productID)}
                        </span>
                      </button>
                    ))}
                  </div>
                </div>

                <div className="lt-card p-6">
                  <SectionLabel className="mb-4">Expected vs Actual</SectionLabel>
                  {comparison ? <>
                    <p className="text-sm text-lt-muted mb-4">Quantities use recognized objects. Observed rows and orders describe visible geometry; placement compliance is unavailable.</p>
                    <div className="overflow-x-auto">
                      <table className="w-full text-sm text-left text-lt-muted">
                        <thead><tr>{['Product', 'Expected quantity', 'Recognized quantity', 'Missing', 'Extra', 'Expected row / order', 'Observed rows / orders', 'Position text', 'Quantity / presence status'].map(title => <th key={title} className="p-2">{title}</th>)}</tr></thead>
                        <tbody>{comparison.products.map(product => <tr key={product.productId} className="border-t border-lt-border">
                          <td className="p-2">{product.productName || nameFor(product.productId)}</td>
                          <td className="p-2">{valueOrUnavailable(product.expectedQuantity)}</td>
                          <td className="p-2">{product.actualQuantity}</td>
                          <td className="p-2">{valueOrUnavailable(product.missingQuantity)}</td>
                          <td className="p-2">{valueOrUnavailable(product.extraQuantity)}</td>
                          <td className="p-2">{valueOrUnavailable(product.expectedRow)} / {valueOrUnavailable(product.expectedOrder)}</td>
                          <td className="p-2">{product.observedRows.length ? product.observedRows.join(', ') : 'No recognized objects'} / {product.observedOrders.length ? product.observedOrders.join(', ') : 'No recognized objects'}</td>
                          <td className="p-2">{product.expectedPosition || 'Unspecified'}</td>
                          <td className="p-2">{product.status}</td>
                        </tr>)}</tbody>
                      </table>
                    </div>
                    {!comparison.products.length && <p className="text-sm text-lt-muted">No expected or recognized products.</p>}
                  </> : <p className="text-sm text-lt-muted">Compliance comparison is unavailable for this session. Legacy recognition scores are not displayed as compliance.</p>}
                  {planogram && <Link to={`/planograms/${planogram.planogramId}`} className="mt-4 block text-sm text-[#e8702a]">
                    View current planogram expectations
                  </Link>}
                </div>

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
                  <SectionLabel className="mb-4">Compliance Score</SectionLabel>
                  <p className="text-center text-6xl font-semibold text-lt-text">
                    {typeof score === 'number' ? `${score.toFixed(1)}%` : <span className="text-2xl">Unavailable</span>}
                  </p>
                  <p className="mt-3 text-sm text-lt-muted">Quantity coverage: {comparison?.quantityScore == null ? 'Unavailable' : `${comparison.quantityScore.toFixed(1)}%`}</p>
                  <p className="mt-3 text-sm text-lt-muted">Recognized objects: {session.recognitionScore == null ? 'Unavailable' : `${session.recognitionScore.toFixed(1)}%`}</p>
                  <p className="mt-3 text-sm text-lt-muted">Quantity coverage = matched expected units / expected units. Extra and unknown objects are reported separately. Overall compliance is unavailable when requested dimensions cannot be assessed.</p>
                  {comparison?.limitations.map((limitation, index) => <p key={index} className="mt-3 text-xs text-lt-muted">{limitation}</p>)}
                </div>

                <div className="lt-card p-5">
                  <SectionLabel className="mb-4">Reported KPIs</SectionLabel>
                  <p className="text-sm text-lt-muted mb-4">Detected: {detections.length}</p>
                  <p className="text-sm text-lt-muted">Missing products: {valueOrUnavailable(comparison?.missingProductCount)}</p>
                  <p className="text-sm text-lt-muted">Missing units: {valueOrUnavailable(comparison?.missingUnits)}</p>
                  <p className="text-sm text-lt-muted">Extra units: {valueOrUnavailable(comparison?.extraUnits)}</p>
                  <p className="text-sm text-lt-muted">Misplaced: {valueOrUnavailable(comparison?.misplacedCount)}</p>
                  <p className="text-sm text-lt-muted">Unknown: {valueOrUnavailable(comparison?.unknownCount)}</p>
                  {(comparison ? session.sessionKpiResults ?? [] : []).map((kpi, index) => (
                    <div key={index} className="border-t border-lt-border py-3 text-sm text-lt-muted">
                      <p>{kpi.kpiType}: {valueOrUnavailable(kpi.score)}</p>
                      <p>Reported violations: {valueOrUnavailable(kpi.violationCount)}</p>
                      {(kpi.violationDetail ?? []).map((issue, issueIndex) =>
                        <p key={issueIndex} className="mt-2">{issue.issueType}: {issue.issueDescription}</p>)}
                    </div>
                  ))}
                  {(!comparison || !session.sessionKpiResults?.length) && <p className="text-sm text-lt-muted">No authoritative compliance KPIs returned.</p>}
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
