import React from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyses } from '../data/analyses';

const Overview: React.FC = () => {
  const metrics = [
    { label: 'Average Compliance', value: '94.2%', accent: true },
    { label: 'Analyzed Shelves', value: '128', accent: false },
    { label: 'Products Detected', value: '2,481', accent: false },
    { label: 'Issues Found', value: '137', accent: false },
  ];

  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Planogram Intelligence</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
              Monitor shelf compliance and understand every detected product.
            </h1>
          </div>

          {/* Metrics Grid */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-12">
            {metrics.map((metric) => (
              <div
                key={metric.label}
                className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6"
              >
                <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-3">
                  {metric.label}
                </span>
                <span
                  className={`text-3xl sm:text-4xl font-semibold tabular-nums ${
                    metric.accent ? 'text-[#B8FF5A]' : 'text-white'
                  }`}
                >
                  {metric.value}
                </span>
              </div>
            ))}
          </div>

          {/* Recent Analyses */}
          <div>
            <div className="flex items-center justify-between mb-6">
              <SectionLabel>Recent Analyses</SectionLabel>
              <Link
                to="/history"
                className="text-white/50 hover:text-white text-sm transition-colors"
              >
                View All
              </Link>
            </div>

            <div className="space-y-3">
              {analyses.map((analysis) => (
                <Link
                  key={analysis.id}
                  to={`/results/${analysis.id}`}
                  className="block bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-5 hover:border-white/[0.12] transition-colors"
                >
                  <div className="flex items-center justify-between">
                    <div className="flex-1">
                      <div className="flex items-center gap-3 mb-2">
                        <h3 className="text-white font-medium">{analysis.planogramName}</h3>
                        <span className="text-white/40 text-sm">{analysis.aisle}</span>
                      </div>
                      <p className="text-white/50 text-sm">{analysis.date}</p>
                    </div>
                    <div className="text-right">
                      <span className="text-[#B8FF5A] text-2xl font-semibold tabular-nums">
                        {analysis.compliance}%
                      </span>
                      <p className="text-white/40 text-xs mt-1">Compliance</p>
                    </div>
                  </div>
                </Link>
              ))}
            </div>
          </div>

          {/* Quick Actions */}
          <div className="mt-12 grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Link
              to="/analyze"
              className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 hover:border-[#B8FF5A]/30 transition-colors group"
            >
              <span className="text-[10px] tracking-[0.2em] text-[#B8FF5A] uppercase font-medium block mb-3">
                Quick Action
              </span>
              <h3 className="text-white font-medium text-lg mb-2 group-hover:text-[#B8FF5A] transition-colors">
                Analyze a Shelf
              </h3>
              <p className="text-white/50 text-sm">
                Upload a shelf image and run Computer Vision analysis
              </p>
            </Link>

            <Link
              to="/planograms"
              className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 hover:border-white/[0.12] transition-colors group"
            >
              <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium block mb-3">
                Manage
              </span>
              <h3 className="text-white font-medium text-lg mb-2 group-hover:text-white/80 transition-colors">
                Explore Planograms
              </h3>
              <p className="text-white/50 text-sm">
                View and manage expected shelf layouts
              </p>
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Overview;
