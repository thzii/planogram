import React, { useState, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { getSessionStatus } from '../api/inspections';

const Results: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [selectedDetection, setSelectedDetection] = useState<string | null>(null);
  const [analysis, setAnalysis] = useState<any>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetchResult = async () => {
      try {
        if (!id) return;
        const res = await getSessionStatus(id);
        
        const dataStr = localStorage.getItem('analysisData');
        let imageUrl = '';
        if (dataStr) {
          imageUrl = JSON.parse(dataStr).imageUrl;
        }

        let recognized = 0;
        let correctPosition = 0;
        let misplaced = 0;
        let unknown = 0;
        
        // Find all misplaced violations from KPI to know which objects are misplaced
        const misplacedObjectIds = new Set<string>();
        res.sessionKpiResults?.forEach((kpi) => {
          kpi.violationDetail?.forEach((v) => {
            if (v.issueType === 'MISPLACED' && v.causedByObjectId) {
              misplacedObjectIds.add(v.causedByObjectId);
            }
          });
        });

        const mappedDetections = (res.detectedObjects || []).map((d: any) => {
          let status = 'MATCHED';
          if (d.productID === 'UNKNOWN') {
            status = 'UNKNOWN';
            unknown++;
          } else if (misplacedObjectIds.has(d.objectID)) {
            status = 'MISPLACED';
            misplaced++;
            recognized++;
          } else {
            correctPosition++;
            recognized++;
          }

          return {
            id: d.objectID,
            productId: d.productID || 'Unknown',
            productName: d.productID === 'UNKNOWN' ? 'Unknown Product' : `Product ${d.productID.substring(0,6)}`,
            confidence: d.confidenceScore || 0,
            status: status,
            x: d.bboxX || 0,
            y: d.bboxY || 0,
            width: d.bboxW || 0,
            height: d.bboxH || 0,
            expectedRow: d.detectedRowIndex || '-',
            expectedColumn: '-',
            actualRow: d.detectedRowIndex || '-',
            actualColumn: '-',
          };
        });

        const totalDetected = res.detectedObjects?.length || 0;

        setAnalysis({
          id: res.sessionId,
          planogramName: 'Shelf Analysis', // Could fetch from planogram API
          aisle: '',
          date: new Date().toLocaleDateString(),
          imageUrl: imageUrl,
          compliance: Math.round(res.totalComplianceScore || 0),
          totalDetected,
          recognized,
          correctPosition,
          misplaced,
          missing: 0, // Mock for now
          unknown,
          detections: mappedDetections
        });
      } catch (err) {
        console.error("Failed to load results:", err);
      } finally {
        setLoading(false);
      }
    };
    
    fetchResult();
  }, [id]);

  if (loading) {
    return (
      <div className="min-h-screen bg-lt-bg flex items-center justify-center">
        <div className="text-lt-text">Loading results...</div>
      </div>
    );
  }

  if (!analysis) {
    return (
      <div className="min-h-screen bg-lt-bg flex items-center justify-center">
        <div className="text-center">
          <p className="text-lt-muted">Analysis not found or still processing</p>
          <Link to="/overview" className="text-[#e8702a] mt-4 inline-block font-medium">
            Back to Overview
          </Link>
        </div>
      </div>
    );
  }

  const getStatusColor = (status: string) => {
    switch (status) {
      case 'MATCHED':
        return 'text-[#3D8B41] border-[#3D8B41]';
      case 'MISPLACED':
        return 'text-[#e8702a] border-[#e8702a]';
      case 'UNKNOWN':
        return 'text-lt-muted border-lt-border-strong';
      default:
        return 'text-lt-muted border-lt-border-strong';
    }
  };

  const getStatusBg = (status: string) => {
    switch (status) {
      case 'MATCHED':
        return 'bg-[#3D8B41]/10';
      case 'MISPLACED':
        return 'bg-[#e8702a]/10';
      case 'UNKNOWN':
        return 'bg-lt-elevated';
      default:
        return 'bg-lt-elevated';
    }
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          {/* Header */}
          <div className="mb-8">
            <div className="mb-6">
              <Link
                to="/overview"
                className="inline-flex items-center gap-2 text-lt-muted hover:text-lt-text text-sm transition-colors font-medium"
              >
                ← Back to Overview
              </Link>
            </div>

            <SectionLabel className="mb-4">Analysis Result</SectionLabel>
            <div className="flex items-center gap-4">
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
                {analysis.planogramName}
              </h1>
              <span className="text-lt-muted text-sm">{analysis.aisle}</span>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Main Image Area */}
            <div className="lg:col-span-2 space-y-6">
              {/* Shelf Image with Detections */}
              <div className="lt-card overflow-hidden">
                <div className="px-5 py-4 border-b border-lt-border flex items-center justify-between">
                  <span className="text-xs tracking-[0.15em] text-lt-dim uppercase font-medium">
                    Shelf Analysis
                  </span>
                  <span className="text-[10px] text-lt-dim">
                    {analysis.date}
                  </span>
                </div>

                <div className="relative aspect-video bg-lt-elevated">
                  {analysis.imageUrl ? (
                    <img
                      src={analysis.imageUrl}
                      alt="Analyzed shelf"
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    <div className="w-full h-full flex items-center justify-center text-lt-muted">
                      No Image Provided
                    </div>
                  )}

                  {/* Detection Overlays */}
                  {analysis.detections.map((detection: any) => (
                    <div
                      key={detection.id}
                      className="absolute cursor-pointer hover:z-10"
                      style={{
                        left: `${detection.x}%`,
                        top: `${detection.y}%`,
                        width: `${detection.width}%`,
                        height: `${detection.height}%`,
                      }}
                      onClick={() => setSelectedDetection(detection.id)}
                    >
                      <div
                        className={`absolute inset-0 border-2 rounded-sm ${getStatusColor(detection.status).split(' ')[1]} opacity-70 hover:opacity-100 transition-opacity`}
                      />
                      <div className="absolute -top-6 left-0 flex items-center gap-2">
                        <span
                          className={`text-[8px] font-semibold tracking-wider px-2 py-0.5 rounded-sm uppercase whitespace-nowrap ${getStatusBg(detection.status)} ${getStatusColor(detection.status).split(' ')[0]}`}
                        >
                          {detection.status}
                        </span>
                        {detection.confidence > 0 && (
                          <span className={`text-[8px] font-mono ${getStatusColor(detection.status).split(' ')[0]}`}>
                            {(detection.confidence * 100).toFixed(1)}%
                          </span>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              {/* Expected vs Actual */}
              <div className="lt-card p-6">
                <SectionLabel className="mb-6">Expected vs Actual</SectionLabel>
                
                <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                  {/* Expected */}
                  <div>
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                      Expected Planogram
                    </span>
                    <div className="lt-inner p-4">
                      <div className="grid gap-1" style={{ gridTemplateColumns: `repeat(${analysis.detections.length > 0 ? 8 : 4}, 1fr)` }}>
                        {[...Array(24)].map((_, i) => (
                          <div
                            key={i}
                            className="aspect-square bg-[#3D8B41]/10 border border-[#3D8B41]/30 rounded-sm flex items-center justify-center text-[#3D8B41] text-xs font-mono"
                          >
                            {String.fromCharCode(65 + (i % 6))}
                          </div>
                        ))}
                      </div>
                    </div>
                  </div>

                  {/* Actual */}
                  <div>
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                      Actual Shelf
                    </span>
                    <div className="lt-inner p-4">
                      <div className="grid gap-1" style={{ gridTemplateColumns: `repeat(${analysis.detections.length > 0 ? 8 : 4}, 1fr)` }}>
                        {[...Array(24)].map((_, i) => {
                          const detection = analysis.detections[i];
                          if (detection) {
                            return (
                              <div
                                key={i}
                                className={`aspect-square rounded-sm flex items-center justify-center text-xs font-mono ${getStatusBg(detection.status)} ${getStatusColor(detection.status).split(' ')[0]} border ${getStatusColor(detection.status).split(' ')[1]}`}
                              >
                                {detection.status === 'UNKNOWN' ? '?' : String.fromCharCode(65 + (i % 6))}
                              </div>
                            );
                          }
                          return (
                            <div
                              key={i}
                              className="aspect-square bg-lt-elevated border border-lt-border rounded-sm"
                            />
                          );
                        })}
                      </div>
                    </div>
                  </div>
                </div>

                <div className="mt-6 flex items-center gap-6 text-sm">
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-[#3D8B41]/10 border border-[#3D8B41]" />
                    <span className="text-lt-muted">Matched</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-[#e8702a]/10 border border-[#e8702a]" />
                    <span className="text-lt-muted">Misplaced</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-lt-elevated border border-lt-border-strong" />
                    <span className="text-lt-muted">Unknown</span>
                  </div>
                </div>
              </div>
            </div>

            {/* Sidebar */}
            <div className="space-y-4">
              {/* Compliance Score */}
              <div className="lt-card p-6">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                  Planogram Compliance
                </span>
                <div className="text-center">
                  <span
                    className="text-6xl font-semibold tabular-nums"
                    style={{ color: analysis.compliance >= 90 ? '#3D8B41' : analysis.compliance >= 75 ? '#e8702a' : '#DC2626' }}
                  >
                    {analysis.compliance}%
                  </span>
                </div>
              </div>

              {/* Metrics */}
              <div className="lt-card p-5">
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-4">
                  Detection Summary
                </span>
                <div className="space-y-3">
                  {[
                    { label: 'Detected', value: analysis.totalDetected },
                    { label: 'Recognized', value: analysis.recognized },
                    { label: 'Correct Position', value: analysis.correctPosition, accent: true },
                    { label: 'Misplaced', value: analysis.misplaced },
                    { label: 'Missing', value: analysis.missing },
                    { label: 'Unknown', value: analysis.unknown },
                  ].map((metric) => (
                    <div key={metric.label} className="flex items-center justify-between">
                      <span className="text-lt-muted text-sm">{metric.label}</span>
                      <span
                        className="text-sm font-semibold tabular-nums"
                        style={metric.accent ? { color: '#3D8B41' } : { color: '#0F1115' }}
                      >
                        {metric.value}
                      </span>
                    </div>
                  ))}
                </div>
              </div>

              {/* Detection Detail Panel */}
              {selectedDetection && (
                <div className="lt-card p-5">
                  <div className="flex items-center justify-between mb-4">
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">
                      Product Detail
                    </span>
                    <button
                      onClick={() => setSelectedDetection(null)}
                      className="text-lt-muted hover:text-lt-text text-xs font-medium transition-colors"
                    >
                      Close
                    </button>
                  </div>

                  {(() => {
                    const detection = analysis.detections.find((d: any) => d.id === selectedDetection);
                    if (!detection) return null;

                    return (
                      <div className="space-y-4">
                        <div>
                          <span className="text-lt-dim text-xs block mb-1">Product</span>
                          <span className="text-lt-text font-medium">{detection.productName}</span>
                        </div>

                        <div>
                          <span className="text-lt-dim text-xs block mb-1">Product ID</span>
                          <span className="text-lt-muted text-sm font-mono">{detection.productId}</span>
                        </div>

                        {detection.confidence > 0 && (
                          <div>
                            <span className="text-lt-dim text-xs block mb-1">Confidence</span>
                            <span className="text-sm font-mono font-semibold" style={{ color: '#3D8B41' }}>
                              {(detection.confidence * 100).toFixed(1)}%
                            </span>
                          </div>
                        )}

                        <div>
                          <span className="text-lt-dim text-xs block mb-1">Status</span>
                          <span
                            className={`inline-block text-xs font-semibold px-2 py-1 rounded-sm ${getStatusBg(detection.status)} ${getStatusColor(detection.status).split(' ')[0]}`}
                          >
                            {detection.status}
                          </span>
                        </div>

                        {detection.status !== 'UNKNOWN' && (
                          <>
                            <div>
                              <span className="text-lt-dim text-xs block mb-1">Expected Position</span>
                              <span className="text-lt-text text-sm">
                                Row {detection.expectedRow} / Column {detection.expectedColumn}
                              </span>
                            </div>

                            <div>
                              <span className="text-lt-dim text-xs block mb-1">Actual Position</span>
                              <span className="text-lt-text text-sm">
                                Row {detection.actualRow} / Column {detection.actualColumn}
                              </span>
                            </div>
                          </>
                        )}
                      </div>
                    );
                  })()}
                </div>
              )}

              {/* Actions */}
              <div className="space-y-3">
                <Link
                  to="/analyze"
                  className="lt-card lt-card-link block w-full p-4 text-center text-lt-muted hover:text-lt-text transition-colors font-medium text-sm"
                >
                  Analyze Another Shelf
                </Link>
                <Link
                  to="/planograms"
                  className="lt-card lt-card-link block w-full p-4 text-center text-lt-muted hover:text-lt-text transition-colors font-medium text-sm"
                >
                  View Planogram
                </Link>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Results;
