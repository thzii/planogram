import React, { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import {
  getSessionStatus,
  type PlanogramComparisonResult,
  type SessionResultResponse,
} from '../api/inspections';
import { fetchPlanogram } from '../api/planograms';
import type { Planogram, PlanogramProduct } from '../data/planograms';

type ComparisonStatus = PlanogramComparisonResult['status'];

type PositionedComparison = PlanogramComparisonResult & {
  bboxX: number;
  bboxY: number;
  bboxW: number;
  bboxH: number;
};

const statusStyles: Record<ComparisonStatus, { text: string; border: string; background: string }> = {
  CORRECT: { text: 'text-[#3D8B41]', border: 'border-[#3D8B41]', background: 'bg-[#3D8B41]/10' },
  MISPLACED: { text: 'text-[#e8702a]', border: 'border-[#e8702a]', background: 'bg-[#e8702a]/10' },
  MISSING: { text: 'text-[#DC2626]', border: 'border-[#DC2626]', background: 'bg-[#DC2626]/10' },
  UNKNOWN: { text: 'text-lt-muted', border: 'border-lt-border-strong', background: 'bg-lt-elevated' },
};

const hasBoundingBox = (item: PlanogramComparisonResult): item is PositionedComparison =>
  item.status !== 'MISSING' &&
  item.bboxX !== null && item.bboxY !== null && item.bboxW !== null && item.bboxH !== null;

const formatMetric = (value: number | null): string => value === null ? '—' : value.toString();

const formatPosition = (row: number | null, order: number | null): string => {
  if (row === null && order === null) return '—';
  const parts: string[] = [];
  if (row !== null) parts.push(`Row ${row}`);
  if (order !== null) parts.push(`Order ${order}`);
  return parts.join(' / ');
};

const formatDate = (value: string | null): string | null => {
  if (!value) return null;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? null : date.toLocaleString();
};

const Results: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [session, setSession] = useState<SessionResultResponse | null>(null);
  const [planogram, setPlanogram] = useState<Planogram | null>(null);
  const [selectedComparisonId, setSelectedComparisonId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    const loadResult = async () => {
      if (!id) {
        setError('A session ID is required to view analysis results.');
        setLoading(false);
        return;
      }
      try {
        const result = await getSessionStatus(id);
        if (cancelled) return;
        setSession(result);
        if (result.status === 'COMPLETED' && result.planogramId) {
          try {
            const metadata = await fetchPlanogram(result.planogramId);
            if (!cancelled) setPlanogram(metadata);
          } catch {
            if (!cancelled) setPlanogram(null);
          }
        }
      } catch {
        if (!cancelled) setError('Unable to load this analysis result. Please try again.');
      } finally {
        if (!cancelled) setLoading(false);
      }
    };
    void loadResult();
    return () => { cancelled = true; };
  }, [id]);

  const comparisonResults = useMemo(() => session?.comparisonResults ?? [], [session?.comparisonResults]);
  const productsById = useMemo(() => {
    const products = new Map<string, PlanogramProduct>();
    for (const product of planogram?.products ?? []) products.set(product.productId, product);
    return products;
  }, [planogram]);
  const overlayItems = useMemo(() => comparisonResults.filter(hasBoundingBox), [comparisonResults]);
  const selectedItem = useMemo(
    () => comparisonResults.find((item) => item.comparisonID === selectedComparisonId) ?? null,
    [comparisonResults, selectedComparisonId],
  );

  const productLabel = (item: PlanogramComparisonResult): string => {
    if (item.status === 'UNKNOWN' || !item.productID || item.productID === 'UNKNOWN') return 'Unknown product';
    const product = productsById.get(item.productID);
    return product?.productName?.trim() || product?.skuCode?.trim() || item.productID;
  };

  const renderPageMessage = (title: string, message: string) => (
    <div className="min-h-screen bg-lt-bg">
      <Navbar />
      <div className="min-h-screen px-5 pt-24 flex items-center justify-center">
        <div className="lt-card max-w-lg w-full p-8 text-center">
          <h1 className="font-space text-2xl font-semibold text-lt-text">{title}</h1>
          <p className="mt-3 text-lt-muted text-sm leading-relaxed">{message}</p>
          <Link to="/overview" className="text-[#e8702a] mt-6 inline-block text-sm font-medium">Back to Overview</Link>
        </div>
      </div>
    </div>
  );

  if (loading) return renderPageMessage('Loading analysis result...', 'Fetching the latest session data.');
  if (error || !session) return renderPageMessage('Analysis unavailable', error ?? 'The session could not be found.');
  if (session.status === 'FAILED') {
    return renderPageMessage('Analysis failed', session.errorMessage || 'The analysis could not be completed. Please try again.');
  }
  if (session.status !== 'COMPLETED') {
    return renderPageMessage('Analysis is not complete', `This session is currently ${session.status.toLowerCase()}. Open this page again after processing finishes.`);
  }

  const imageUrl = session.resultImageUrl || session.originalImageUrl;
  const hasAnnotatedImage = Boolean(session.resultImageUrl);
  const capturedAt = formatDate(session.createdAt);
  const score = session.totalComplianceScore ?? null;
  const scoreColor = score === null ? '#6B7280' : score >= 90 ? '#3D8B41' : score >= 75 ? '#e8702a' : '#DC2626';
  const metrics = [
    { label: 'Expected', value: session.totalExpected ?? null },
    { label: 'Detected', value: session.totalDetected ?? null },
    { label: 'Correct', value: session.correctCount ?? null, accent: true },
    { label: 'Missing', value: session.missingCount ?? null },
    { label: 'Misplaced', value: session.misplacedCount ?? null },
    { label: 'Unknown', value: session.unknownCount ?? null },
  ];

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <div className="pt-24 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          <div className="mb-8">
            <Link to="/overview" className="inline-flex items-center gap-2 text-lt-muted hover:text-lt-text text-sm transition-colors font-medium mb-6">← Back to Overview</Link>
            <SectionLabel className="mb-4">Analysis Result</SectionLabel>
            <div className="flex flex-wrap items-end gap-x-4 gap-y-2">
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
                {planogram?.name || 'Planogram'}
              </h1>
              {planogram?.aisle && <span className="text-lt-muted text-sm pb-1">{planogram.aisle}</span>}
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="lg:col-span-2 space-y-6">
              <div className="lt-card overflow-hidden">
                <div className="px-5 py-4 border-b border-lt-border flex items-center justify-between gap-4">
                  <span className="text-xs tracking-[0.15em] text-lt-dim uppercase font-medium">Shelf image</span>
                  <div className="flex items-center gap-3">
                    {capturedAt && <span className="text-[10px] text-lt-dim">{capturedAt}</span>}
                    {session.resultImageUrl && (
                      <a
                        href={session.resultImageUrl}
                        target="_blank"
                        rel="noreferrer"
                        download={`inspection-${session.sessionId}-annotated.jpg`}
                        className="rounded-full bg-[#e8702a] px-3 py-1.5 text-[10px] font-semibold text-white hover:bg-[#d2611f]"
                      >
                        Download annotated image
                      </a>
                    )}
                  </div>
                </div>
                <div className={`relative bg-lt-elevated ${imageUrl ? '' : 'aspect-video'}`}>
                  {imageUrl ? <img src={imageUrl} alt={hasAnnotatedImage ? 'Annotated shelf analysis' : 'Analyzed shelf'} className="block w-full h-auto" /> : (
                    <div className="absolute inset-0 flex items-center justify-center text-lt-muted">No shelf image available</div>
                  )}
                  {imageUrl && !hasAnnotatedImage && overlayItems.map((item) => {
                    const style = statusStyles[item.status];
                    return (
                      <button
                        type="button"
                        key={item.comparisonID}
                        aria-label={`View ${productLabel(item)} comparison detail`}
                        className="absolute cursor-pointer hover:z-10 text-left"
                        style={{ left: `${item.bboxX}%`, top: `${item.bboxY}%`, width: `${item.bboxW}%`, height: `${item.bboxH}%` }}
                        onClick={() => setSelectedComparisonId(item.comparisonID)}
                      >
                        <span className={`absolute inset-0 border-2 rounded-sm ${style.border} opacity-70 hover:opacity-100 transition-opacity`} />
                        <span className={`absolute -top-6 left-0 text-[8px] font-semibold tracking-wider px-2 py-0.5 rounded-sm uppercase whitespace-nowrap ${style.background} ${style.text}`}>{item.status}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="lt-card p-6">
                <div className="flex items-center justify-between gap-4 mb-6">
                  <SectionLabel>Comparison Details</SectionLabel>
                  <span className="text-xs text-lt-dim">{comparisonResults.length} items</span>
                </div>
                {!Array.isArray(session.comparisonResults) ? (
                  <p className="text-lt-muted text-sm py-8 text-center">No detailed comparison available</p>
                ) : comparisonResults.length === 0 ? (
                  <p className="text-lt-muted text-sm py-8 text-center">No comparison items were returned</p>
                ) : (
                  <div className="space-y-3">
                    {comparisonResults.map((item) => {
                      const style = statusStyles[item.status];
                      const product = item.productID ? productsById.get(item.productID) : null;
                      const hasExpectedPosition = item.expectedRow !== null || item.expectedOrder !== null;
                      return (
                        <button type="button" key={item.comparisonID} onClick={() => setSelectedComparisonId(item.comparisonID)} className="lt-inner w-full p-4 text-left hover:border-lt-border-strong transition-colors">
                          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                            <div className="min-w-0">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className={`text-[10px] font-semibold px-2 py-1 rounded-sm ${style.background} ${style.text}`}>{item.status}</span>
                                <span className="text-lt-text text-sm font-medium truncate">{productLabel(item)}</span>
                              </div>
                              <div className="mt-2 text-xs text-lt-dim flex flex-wrap gap-x-4 gap-y-1">
                                {product?.skuCode && <span>SKU: {product.skuCode}</span>}
                                {item.productID && <span>ID: {item.productID}</span>}
                              </div>
                            </div>
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1 text-xs shrink-0">
                              <span className="text-lt-muted">Expected: <span className="text-lt-text">{hasExpectedPosition ? formatPosition(item.expectedRow, item.expectedOrder) : item.status === 'MISPLACED' ? 'Not expected in this planogram' : '—'}</span></span>
                              <span className="text-lt-muted">Detected: <span className="text-lt-text">{formatPosition(item.detectedRow, item.detectedOrder)}</span></span>
                            </div>
                          </div>
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>

            <div className="space-y-4">
              <div className="lt-card p-6">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">Planogram Compliance</span>
                <div className="text-center">
                  <span className="text-6xl font-semibold tabular-nums" style={{ color: scoreColor }}>{score === null ? '—' : `${score.toFixed(2)}%`}</span>
                  <p className="mt-3 text-sm text-lt-muted">Grade: <span className="text-lt-text font-semibold">{session.complianceGrade || '—'}</span></p>
                </div>
              </div>

              <div className="lt-card p-5">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">Compliance Summary</span>
                <div className="space-y-3">
                  {metrics.map((metric) => (
                    <div key={metric.label} className="flex items-center justify-between">
                      <span className="text-lt-muted text-sm">{metric.label}</span>
                      <span className="text-sm font-semibold tabular-nums" style={{ color: metric.accent ? '#3D8B41' : '#0F1115' }}>{formatMetric(metric.value)}</span>
                    </div>
                  ))}
                </div>
              </div>

              {selectedItem && (
                <div className="lt-card p-5">
                  <div className="flex items-center justify-between mb-4">
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">Comparison Detail</span>
                    <button type="button" onClick={() => setSelectedComparisonId(null)} className="text-lt-muted hover:text-lt-text text-xs font-medium transition-colors">Close</button>
                  </div>
                  <div className="space-y-4 text-sm">
                    <div><span className="text-lt-dim text-xs block mb-1">Product</span><span className="text-lt-text font-medium">{productLabel(selectedItem)}</span></div>
                    {selectedItem.productID && <div><span className="text-lt-dim text-xs block mb-1">Product ID</span><span className="text-lt-muted font-mono break-all">{selectedItem.productID}</span></div>}
                    <div><span className="text-lt-dim text-xs block mb-1">Status</span><span className={`inline-block text-xs font-semibold px-2 py-1 rounded-sm ${statusStyles[selectedItem.status].background} ${statusStyles[selectedItem.status].text}`}>{selectedItem.status}</span></div>
                    <div><span className="text-lt-dim text-xs block mb-1">Expected Position</span><span className="text-lt-text">{selectedItem.expectedRow === null && selectedItem.expectedOrder === null ? selectedItem.status === 'MISPLACED' ? 'Not expected in this planogram' : '—' : formatPosition(selectedItem.expectedRow, selectedItem.expectedOrder)}</span></div>
                    <div><span className="text-lt-dim text-xs block mb-1">Detected Position</span><span className="text-lt-text">{formatPosition(selectedItem.detectedRow, selectedItem.detectedOrder)}</span></div>
                    <div><span className="text-lt-dim text-xs block mb-1">Recognition Confidence</span><span className="text-lt-text font-mono">{selectedItem.confidenceScore === null ? '—' : `${(selectedItem.confidenceScore * 100).toFixed(1)}%`}</span></div>
                  </div>
                </div>
              )}

              <div className="space-y-3">
                <Link to="/analyze" className="lt-card lt-card-link block w-full p-4 text-center text-lt-muted hover:text-lt-text transition-colors font-medium text-sm">Analyze Another Shelf</Link>
                {session.planogramId && <Link to={`/planograms/${session.planogramId}`} className="lt-card lt-card-link block w-full p-4 text-center text-lt-muted hover:text-lt-text transition-colors font-medium text-sm">View Planogram</Link>}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Results;
