import React, { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { fetchPlanograms } from '../api/planograms';
import type { PlanogramResponse } from '../api/planograms';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';

const Planograms: React.FC = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [planogramsList, setPlanogramsList] = useState<PlanogramResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    fetchPlanograms(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setPlanogramsList(data);
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load planograms.'));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, []);

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="pt-24 pb-20 px-5">
        <div className="max-w-6xl mx-auto">
          {/* Header */}
          <div className="mb-12">
            <SectionLabel className="mb-4">Planograms</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Define and inspect expected shelf layouts.
            </h1>
            {user?.role === 'ADMIN' && <Link to="/planograms/create" className="inline-block mt-6 bg-[#e8702a] hover:bg-[#d2611f] text-white font-medium px-6 py-3 rounded-full transition-colors">
              Create Planogram
            </Link>}
          </div>

          {loading ? (
            <div className="text-center text-lt-muted mt-20">Loading planograms...</div>
          ) : error ? (
            <p role="alert" className="text-center text-red-600">{error}</p>
          ) : (
            /* Planogram Cards */
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {planogramsList.map((planogram) => (
                <Link
                  key={planogram.planogramId}
                  to={`/planograms/${planogram.planogramId}`}
                  className="lt-card lt-card-link block p-6 group"
                >
                  <div className="flex items-center justify-between mb-4">
                    <span className="text-[10px] tracking-[0.2em] text-lt-dim uppercase font-medium">
                      {planogram.planogramId}
                    </span>
                    {planogram.status === 'ACTIVE' && (
                      <span className="text-[8px] tracking-wider uppercase font-semibold text-[#3D8B41] bg-[#3D8B41]/10 px-2 py-0.5 rounded-full">
                        Active
                      </span>
                    )}
                  </div>

                  <h3 className="text-lt-text font-medium text-xl mb-2 group-hover:text-[#e8702a] transition-colors">
                    {planogram.name}
                  </h3>

                  <p className="text-lt-muted text-sm mb-4">{planogram.zoneName || 'Zone not provided'}</p>

                  <div className="space-y-2 pt-4 border-t border-lt-border">
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-lt-dim">Category</span>
                      <span className="text-lt-text font-medium">{[...new Set(planogram.products.map(p => p.categoryName).filter(Boolean))].join(', ') || 'Not provided'}</span>
                    </div>
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-lt-dim">Layout</span>
                      <span className="text-lt-text font-medium">
                        {planogram.layout?.rows ?? '—'} × {planogram.layout?.columns ?? '—'}
                      </span>
                    </div>
                    <div className="flex items-center justify-between text-sm">
                      <span className="text-lt-dim">Products</span>
                      <span className="text-lt-text font-medium">{planogram.products.length}</span>
                    </div>
                  </div>

                  <div className="mt-6 flex gap-3">
                    <button className="flex-1 bg-lt-elevated hover:bg-lt-border text-lt-text text-xs font-medium py-2 rounded-full transition-colors border border-lt-border">
                      View
                    </button>
                    <button 
                      onClick={(event) => {
                        event.preventDefault();
                        event.stopPropagation();
                        navigate(`/analyze?planogramId=${encodeURIComponent(planogram.planogramId)}`);
                      }}
                      className="flex-1 bg-[#e8702a] hover:bg-[#d2611f] text-white text-xs font-medium py-2 rounded-full transition-colors"
                    >
                      Analyze
                    </button>
                  </div>
                </Link>
              ))}
              {planogramsList.length === 0 && (
                <div className="text-lt-muted col-span-3 text-center py-10">No planograms available.</div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default Planograms;
