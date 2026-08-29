import React, { useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyses } from '../data/analyses';

const Results: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [selectedDetection, setSelectedDetection] = useState<string | null>(null);

  const analysis = analyses.find((a) => a.id === id);

  if (!analysis) {
    return (
      <div className="min-h-screen bg-[#08090B] flex items-center justify-center">
        <div className="text-center">
          <p className="text-white/50">Analysis not found</p>
          <Link to="/overview" className="text-[#B8FF5A] mt-4 inline-block">
            Back to Overview
          </Link>
        </div>
      </div>
    );
  }

  const getStatusColor = (status: string) => {
    switch (status) {
      case 'MATCHED':
        return 'text-[#B8FF5A] border-[#B8FF5A]';
      case 'MISPLACED':
        return 'text-[#e8702a] border-[#e8702a]';
      case 'UNKNOWN':
        return 'text-white/50 border-white/30';
      default:
        return 'text-white/50 border-white/30';
    }
  };

  const getStatusBg = (status: string) => {
    switch (status) {
      case 'MATCHED':
        return 'bg-[#B8FF5A]/10';
      case 'MISPLACED':
        return 'bg-[#e8702a]/10';
      case 'UNKNOWN':
        return 'bg-white/5';
      default:
        return 'bg-white/5';
    }
  };

  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-7xl mx-auto">
          {/* Header */}
          <div className="mb-8">
            <div className="mb-6">
              <Link
                to="/overview"
                className="inline-flex items-center gap-2 text-white/50 hover:text-white text-sm transition-colors"
              >
                ← Back to Overview
              </Link>
            </div>

            <SectionLabel className="mb-4">Analysis Result</SectionLabel>
            <div className="flex items-center gap-4">
              <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
                {analysis.planogramName}
              </h1>
              <span className="text-white/40 text-sm">{analysis.aisle}</span>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Main Image Area */}
            <div className="lg:col-span-2 space-y-6">
              {/* Shelf Image with Detections */}
              <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl overflow-hidden">
                <div className="px-5 py-4 border-b border-white/[0.06] flex items-center justify-between">
                  <span className="text-xs tracking-[0.15em] text-white/50 uppercase font-medium">
                    Shelf Analysis
                  </span>
                  <span className="text-[10px] text-white/40">
                    {analysis.date}
                  </span>
                </div>

                <div className="relative aspect-video bg-[#111317]">
                  <img
                    src={analysis.imageUrl}
                    alt="Analyzed shelf"
                    className="w-full h-full object-cover"
                  />

                  {/* Detection Overlays */}
                  {analysis.detections.map((detection) => (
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
                        className={`absolute inset-0 border-2 rounded-sm ${getStatusColor(detection.status).split(' ')[1]} opacity-60 hover:opacity-100 transition-opacity`}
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
              <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6">
                <SectionLabel className="mb-6">Expected vs Actual</SectionLabel>
                
                <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                  {/* Expected */}
                  <div>
                    <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-4">
                      Expected Planogram
                    </span>
                    <div className="bg-[#111317] rounded-xl p-4">
                      <div className="grid gap-1" style={{ gridTemplateColumns: `repeat(${analysis.detections.length > 0 ? 8 : 4}, 1fr)` }}>
                        {[...Array(24)].map((_, i) => (
                          <div
                            key={i}
                            className="aspect-square bg-[#B8FF5A]/20 border border-[#B8FF5A]/30 rounded-sm flex items-center justify-center text-[#B8FF5A] text-xs font-mono"
                          >
                            {String.fromCharCode(65 + (i % 6))}
                          </div>
                        ))}
                      </div>
                    </div>
                  </div>

                  {/* Actual */}
                  <div>
                    <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-4">
                      Actual Shelf
                    </span>
                    <div className="bg-[#111317] rounded-xl p-4">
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
                              className="aspect-square bg-white/5 border border-white/10 rounded-sm"
                            />
                          );
                        })}
                      </div>
                    </div>
                  </div>
                </div>

                <div className="mt-6 flex items-center gap-6 text-sm">
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-[#B8FF5A]/20 border border-[#B8FF5A]" />
                    <span className="text-white/50">Matched</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-[#e8702a]/10 border border-[#e8702a]" />
                    <span className="text-white/50">Misplaced</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <div className="w-3 h-3 rounded-sm bg-white/5 border border-white/30" />
                    <span className="text-white/50">Unknown</span>
                  </div>
                </div>
              </div>
            </div>

            {/* Sidebar */}
            <div className="space-y-4">
              {/* Compliance Score */}
              <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6">
                <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-4">
                  Planogram Compliance
                </span>
                <div className="text-center">
                  <span className="text-6xl font-semibold text-[#B8FF5A] tabular-nums">
                    {analysis.compliance}%
                  </span>
                </div>
              </div>

              {/* Metrics */}
              <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
                <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-4">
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
                      <span className="text-white/45 text-sm">{metric.label}</span>
                      <span className={`text-sm font-semibold tabular-nums ${metric.accent ? 'text-[#B8FF5A]' : 'text-white'}`}>
                        {metric.value}
                      </span>
                    </div>
                  ))}
                </div>
              </div>

              {/* Detection Detail Panel */}
              {selectedDetection && (
                <div className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5">
                  <div className="flex items-center justify-between mb-4">
                    <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium">
                      Product Detail
                    </span>
                    <button
                      onClick={() => setSelectedDetection(null)}
                      className="text-white/40 hover:text-white text-xs"
                    >
                      Close
                    </button>
                  </div>

                  {(() => {
                    const detection = analysis.detections.find((d) => d.id === selectedDetection);
                    if (!detection) return null;

                    return (
                      <div className="space-y-4">
                        <div>
                          <span className="text-white/40 text-xs block mb-1">Product</span>
                          <span className="text-white font-medium">{detection.productName}</span>
                        </div>

                        <div>
                          <span className="text-white/40 text-xs block mb-1">Product ID</span>
                          <span className="text-white/70 text-sm font-mono">{detection.productId}</span>
                        </div>

                        {detection.confidence > 0 && (
                          <div>
                            <span className="text-white/40 text-xs block mb-1">Confidence</span>
                            <span className="text-[#B8FF5A] text-sm font-mono">
                              {(detection.confidence * 100).toFixed(1)}%
                            </span>
                          </div>
                        )}

                        <div>
                          <span className="text-white/40 text-xs block mb-1">Status</span>
                          <span
                            className={`inline-block text-xs font-semibold px-2 py-1 rounded-sm ${getStatusBg(detection.status)} ${getStatusColor(detection.status).split(' ')[0]}`}
                          >
                            {detection.status}
                          </span>
                        </div>

                        {detection.status !== 'UNKNOWN' && (
                          <>
                            <div>
                              <span className="text-white/40 text-xs block mb-1">Expected Position</span>
                              <span className="text-white text-sm">
                                Row {detection.expectedRow} / Column {detection.expectedColumn}
                              </span>
                            </div>

                            <div>
                              <span className="text-white/40 text-xs block mb-1">Actual Position</span>
                              <span className="text-white text-sm">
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
                  className="block w-full bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-4 text-center text-white/70 hover:text-white hover:border-white/[0.12] transition-colors"
                >
                  Analyze Another Shelf
                </Link>
                <Link
                  to="/planograms"
                  className="block w-full bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-4 text-center text-white/70 hover:text-white hover:border-white/[0.12] transition-colors"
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
