import React from 'react';
import { ArrowUpRight } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

const AnalysisPanel: React.FC = () => {
  const navigate = useNavigate();

  const metrics = [
    { label: 'Products detected', value: '18' },
    { label: 'Recognized', value: '16' },
    { label: 'Unknown', value: '2' },
    { label: 'Planogram match', value: '94.2%', accent: true },
  ];

  return (
    <div
      className="absolute bottom-10 sm:bottom-24 left-5 right-5 sm:left-auto sm:right-10 md:right-14 max-w-full sm:max-w-[280px] hero-anim hero-fade"
      style={{ animationDelay: '0.85s' }}
    >
      <div className="bg-black/40 backdrop-blur-xl border border-white/10 rounded-2xl p-5">
        <span className="text-[10px] tracking-[0.2em] text-[#B8FF5A] uppercase font-medium">
          Live Analysis
        </span>

        <div className="mt-4 space-y-2.5">
          {metrics.map((m) => (
            <div key={m.label} className="flex items-center justify-between">
              <span className="text-white/60 text-sm">{m.label}</span>
              <span
                className={`text-sm font-semibold tabular-nums ${
                  m.accent ? 'text-[#B8FF5A]' : 'text-white'
                }`}
              >
                {m.value}
              </span>
            </div>
          ))}
        </div>

        <button
          onClick={() => navigate('/analyze')}
          className="mt-5 w-full flex items-center justify-center gap-2 bg-[#B8FF5A] hover:bg-[#c8ff7a] text-black text-sm font-medium px-7 py-3 rounded-full transition-all hover:scale-[1.03] active:scale-95"
        >
          Analyze Shelf
          <ArrowUpRight className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
};

export default AnalysisPanel;
