import React from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { planograms } from '../data/planograms';

const Planograms: React.FC = () => {
  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Planograms</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
              Define and inspect expected shelf layouts.
            </h1>
          </div>

          {/* Planogram Cards */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {planograms.map((planogram) => (
              <Link
                key={planogram.id}
                to={`/planograms/${planogram.id}`}
                className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 hover:border-white/[0.12] transition-colors group"
              >
                <div className="flex items-center justify-between mb-4">
                  <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium">
                    {planogram.id}
                  </span>
                  {planogram.status === 'ACTIVE' && (
                    <span className="text-[8px] tracking-wider uppercase font-medium text-[#B8FF5A]">
                      Active
                    </span>
                  )}
                </div>

                <h3 className="text-white font-medium text-xl mb-2 group-hover:text-[#B8FF5A] transition-colors">
                  {planogram.name}
                </h3>

                <p className="text-white/50 text-sm mb-4">{planogram.aisle}</p>

                <div className="space-y-2 pt-4 border-t border-white/[0.06]">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-white/40">Category</span>
                    <span className="text-white">{planogram.category}</span>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-white/40">Layout</span>
                    <span className="text-white">
                      {planogram.rows} × {planogram.columns}
                    </span>
                  </div>
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-white/40">Products</span>
                    <span className="text-white">{planogram.totalProducts}</span>
                  </div>
                </div>

                <div className="mt-6 flex gap-3">
                  <button className="flex-1 bg-white/10 hover:bg-white/20 text-white text-xs font-medium py-2 rounded-full transition-colors">
                    View
                  </button>
                  <button className="flex-1 bg-[#e8702a] hover:bg-[#d2611f] text-white text-xs font-medium py-2 rounded-full transition-colors">
                    Analyze
                  </button>
                </div>
              </Link>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};

export default Planograms;
