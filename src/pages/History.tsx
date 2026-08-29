import React, { useState } from 'react';
import { Link } from 'react-router-dom';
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
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Analysis History</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
              Review previous shelf analyses.
            </h1>
          </div>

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
                className={`px-4 py-2 rounded-full text-xs font-medium transition-colors ${
                  filter === f.key
                    ? 'bg-[#B8FF5A] text-black'
                    : 'bg-[#0D0F12] text-white/50 hover:text-white border border-white/[0.06]'
                }`}
              >
                {f.label}
              </button>
            ))}
          </div>

          {/* Analysis List */}
          <div className="space-y-3">
            {filteredAnalyses.map((analysis) => (
              <Link
                key={analysis.id}
                to={`/results/${analysis.id}`}
                className="block bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 hover:border-white/[0.12] transition-colors"
              >
                <div className="flex items-start justify-between">
                  <div className="flex-1">
                    <div className="flex items-center gap-3 mb-2">
                      <h3 className="text-white font-medium text-lg">{analysis.planogramName}</h3>
                      <span className="text-white/40 text-sm">{analysis.aisle}</span>
                    </div>
                    <p className="text-white/50 text-sm mb-4">{analysis.date}</p>

                    <div className="flex flex-wrap gap-4 text-sm">
                      <div className="flex items-center gap-2">
                        <span className="text-white/40">Detected:</span>
                        <span className="text-white">{analysis.totalDetected}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-white/40">Missing:</span>
                        <span className="text-white">{analysis.missing}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-white/40">Misplaced:</span>
                        <span className="text-white">{analysis.misplaced}</span>
                      </div>
                    </div>
                  </div>

                  <div className="text-right ml-6">
                    <span
                      className={`text-3xl font-semibold tabular-nums ${
                        analysis.compliance >= 90 ? 'text-[#B8FF5A]' : analysis.compliance >= 75 ? 'text-[#e8702a]' : 'text-white'
                      }`}
                    >
                      {analysis.compliance}%
                    </span>
                    <p className="text-white/40 text-xs mt-1">Compliance</p>
                  </div>
                </div>
              </Link>
            ))}
          </div>

          {filteredAnalyses.length === 0 && (
            <div className="text-center py-12">
              <p className="text-white/40">No analyses found matching your criteria.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default History;
