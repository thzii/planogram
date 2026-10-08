import React, { useState } from 'react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyses } from '../data/analyses';

const History: React.FC = () => {
  const [filter, setFilter] = useState<'ALL' | 'HIGH' | 'NEEDS_ATTENTION'>('ALL');

  const filteredAnalyses = analyses.filter((analysis) => {
    if (filter === 'ALL') return true;
    if (filter === 'HIGH') return analysis.compliance >= 90;
    if (filter === 'NEEDS_ATTENTION') return analysis.compliance < 90;
    return true;
  });

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Analysis History</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Review previous shelf analyses.
            </h1>
          </div>

          <p className="mb-6 text-sm text-lt-muted">Demo history: these sample entries are not saved analysis sessions.</p>

          {/* Filters */}
          <div className="flex gap-2 mb-8">
            {([
              { key: 'ALL', label: 'All' },
              { key: 'HIGH', label: 'High Compliance' },
              { key: 'NEEDS_ATTENTION', label: 'Needs Attention' },
            ] as const).map((f) => (
              <button
                key={f.key}
                onClick={() => setFilter(f.key)}
                className={`px-4 py-2 rounded-full text-xs font-medium transition-all ${
                  filter === f.key
                    ? 'bg-[#e8702a] text-white shadow-sm'
                    : 'bg-lt-surface text-lt-muted hover:text-lt-text border border-lt-border hover:border-lt-border-strong'
                }`}
              >
                {f.label}
              </button>
            ))}
          </div>

          {/* Analysis List */}
          <div className="space-y-3">
            {filteredAnalyses.map((analysis) => (
              <div
                key={analysis.id}
                className="lt-card lt-card-link block p-6"
              >
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <div className="flex items-center gap-3 mb-2">
                      <h3 className="text-lt-text font-medium text-lg">{analysis.planogramName}</h3>
                      <span className="text-lt-muted text-sm">{analysis.aisle}</span>
                    </div>
                    <p className="text-lt-dim text-sm mb-4">{analysis.date}</p>

                    <div className="flex flex-wrap gap-4 text-sm">
                      <div className="flex items-center gap-2">
                        <span className="text-lt-dim">Detected:</span>
                        <span className="text-lt-text font-medium">{analysis.totalDetected}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-lt-dim">Missing:</span>
                        <span className="text-lt-text font-medium">{analysis.missing}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-lt-dim">Misplaced:</span>
                        <span className="text-lt-text font-medium">{analysis.misplaced}</span>
                      </div>
                    </div>
                  </div>

                  <div className="text-right ml-6">
                    <span
                      className="text-3xl font-semibold tabular-nums"
                      style={{ color: analysis.compliance >= 90 ? '#3D8B41' : analysis.compliance >= 75 ? '#e8702a' : '#DC2626' }}
                    >
                      {analysis.compliance}%
                    </span>
                    <p className="text-lt-dim text-xs mt-1">Compliance</p>
                  </div>
                </div>
              </div>
            ))}
          </div>

          {filteredAnalyses.length === 0 && (
            <div className="text-center py-12">
              <p className="text-lt-muted">No analyses found matching your criteria.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default History;
