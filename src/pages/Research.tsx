import React from 'react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

const Research: React.FC = () => {
  const researchAreas = [
    {
      id: 'GCD',
      name: 'Generalized Category Discovery',
      description: 'Automatically discover new product categories from unlabeled shelf data without prior knowledge.',
      status: 'Experimental',
    },
    {
      id: 'OOD',
      name: 'Out-of-Distribution Detection',
      description: 'Identify products that deviate significantly from known training distributions.',
      status: 'Future Extension',
    },
    {
      id: 'NCD',
      name: 'Novel Category Discovery',
      description: 'Detect and categorize previously unseen product types in retail environments.',
      status: 'Future Extension',
    },
  ];

  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Research</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
              Extending product discovery beyond known categories.
            </h1>
            <p className="mt-4 text-white/50 text-base max-w-[600px] leading-relaxed">
              Explore advanced Computer Vision research directions for automated product recognition and category discovery in retail environments.
            </p>
          </div>

          {/* Research Cards */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {researchAreas.map((area) => (
              <div
                key={area.id}
                className="bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6 hover:border-white/[0.12] transition-colors"
              >
                <div className="flex items-center justify-between mb-4">
                  <span className="text-[10px] tracking-[0.2em] text-white/40 uppercase font-medium">
                    {area.id}
                  </span>
                  <span
                    className={`text-[8px] tracking-wider uppercase font-medium ${
                      area.status === 'Experimental' ? 'text-[#e8702a]' : 'text-white/40'
                    }`}
                  >
                    {area.status}
                  </span>
                </div>

                <h3 className="text-white font-medium text-xl mb-3">
                  {area.name}
                </h3>

                <p className="text-white/50 text-sm leading-relaxed">
                  {area.description}
                </p>
              </div>
            ))}
          </div>

          {/* Note */}
          <div className="mt-12 bg-[#0D0F12] border border-white/[0.06] rounded-2xl p-6">
            <div className="flex items-start gap-4">
              <div className="w-10 h-10 rounded-full bg-[#B8FF5A]/10 flex items-center justify-center flex-shrink-0">
                <svg className="w-5 h-5 text-[#B8FF5A]" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              </div>
              <div>
                <h4 className="text-white font-medium mb-2">Research Note</h4>
                <p className="text-white/50 text-sm leading-relaxed">
                  These research directions represent future extensions to the PLANORA system. The current implementation focuses on core Planogram compliance analysis with known product categories. Research modules will be integrated as the system evolves.
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Research;
