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
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Planogram Intelligence</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Monitor shelf compliance and understand every detected product.
            </h1>
          </div>

          {/* Metrics Grid */}
          <p className="mb-6 text-sm text-lt-muted">Demo dashboard: metrics and recent analyses are sample data.</p>
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-12">
            {metrics.map((metric) => (
              <div
                key={metric.label}
                className="lt-card p-6"
              >
                <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-3">
                  {metric.label}
                </span>
                <span
                  className={`text-3xl sm:text-4xl font-semibold tabular-nums ${
                    metric.accent ? 'text-[#B8FF5A]' : 'text-lt-text'
                  }`}
                  style={metric.accent ? { color: '#5BA85F' } : {}}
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
                className="text-lt-muted hover:text-lt-text text-sm transition-colors font-medium"
              >
                View All →
              </Link>
            </div>

            <div className="space-y-3">
              {analyses.map((analysis) => (
                <div
                  key={analysis.id}
                  className="lt-card lt-card-link block p-5"
                >
                  <div className="flex items-center justify-between">
                    <div className="flex-1">
                      <div className="flex items-center gap-3 mb-2">
                        <h3 className="text-lt-text font-medium">{analysis.planogramName}</h3>
                        <span className="text-lt-muted text-sm">{analysis.aisle}</span>
                      </div>
                      <p className="text-lt-dim text-sm">{analysis.date}</p>
                    </div>
                    <div className="text-right">
                      <span
                        className="text-2xl font-semibold tabular-nums"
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
          </div>

          {/* Quick Actions */}
          <div className="mt-12 grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Link
              to="/analyze"
              className="lt-card lt-card-link block p-6 group hover:border-[#e8702a]/30"
            >
              <span className="text-[10px] tracking-[0.2em] text-[#e8702a] uppercase font-medium block mb-3">
                Quick Action
              </span>
              <h3 className="text-lt-text font-medium text-lg mb-2 group-hover:text-[#e8702a] transition-colors">
                Analyze a Shelf
              </h3>
              <p className="text-lt-muted text-sm">
                Upload a shelf image and run Computer Vision analysis
              </p>
            </Link>

            <Link
              to="/planograms"
              className="lt-card lt-card-link block p-6 group"
            >
              <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium block mb-3">
                Manage
              </span>
              <h3 className="text-lt-text font-medium text-lg mb-2 group-hover:text-lt-muted transition-colors">
                Explore Planograms
              </h3>
              <p className="text-lt-muted text-sm">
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
