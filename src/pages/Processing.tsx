import React, { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyzeShelf, getSessionStatus } from '../api/inspections';

const processingSteps = [
  { number: '01', label: 'Reading shelf image' },
  { number: '02', label: 'Detecting products' },
  { number: '03', label: 'Understanding product positions' },
  { number: '04', label: 'Comparing Planogram' },
  { number: '05', label: 'Generating compliance report' },
];

const Processing: React.FC = () => {
  const navigate = useNavigate();
  const [currentStep, setCurrentStep] = useState(0);
  const sessionIdRef = useRef<string | null>(null);

  useEffect(() => {
    // Fake progress for UI visually
    const progressInterval = setInterval(() => {
      setCurrentStep((prev) => {
        if (prev < processingSteps.length - 2) {
          return prev + 1;
        }
        return prev;
      });
    }, 1500);

    const initAnalysis = async () => {
      try {
        const dataStr = localStorage.getItem('analysisData');
        if (!dataStr) {
          navigate('/analyze');
          return;
        }
        const data = JSON.parse(dataStr);
        
        // Start analysis
        const res = await analyzeShelf({
          planogramId: data.planogramId,
          originalImageUrl: data.imageUrl,
          // storeId is optional, omitted for now
        });
        
        sessionIdRef.current = res.sessionId;
        
        // Polling status
        const pollInterval = setInterval(async () => {
          if (!sessionIdRef.current) return;
          try {
            const statusRes = await getSessionStatus(sessionIdRef.current);
            if (statusRes.status === 'COMPLETED') {
              clearInterval(pollInterval);
              clearInterval(progressInterval);
              setCurrentStep(4); // all done
              setTimeout(() => {
                navigate(`/results/${sessionIdRef.current}`);
              }, 1000);
            } else if (statusRes.status === 'FAILED') {
              clearInterval(pollInterval);
              clearInterval(progressInterval);
              alert("Analysis failed.");
              navigate('/analyze');
            }
          } catch (e) {
            console.error("Polling error", e);
          }
        }, 3000);

      } catch (e) {
        console.error("Error starting analysis", e);
        navigate('/analyze');
      }
    };

    initAnalysis();

    return () => {
      clearInterval(progressInterval);
    };
  }, [navigate]);

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="flex items-center justify-center min-h-screen px-5">
        <div className="max-w-2xl w-full">
          <SectionLabel className="mb-6 text-center block">Analyzing Shelf</SectionLabel>
          
          <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text text-center mb-16" style={{ letterSpacing: '-0.04em' }}>
            Processing your shelf image
          </h1>

          <div className="space-y-6">
            {processingSteps.map((step, index) => {
              const isCompleted = index < currentStep;
              const isCurrent = index === currentStep;
              const isPending = index > currentStep;

              return (
                <div
                  key={step.number}
                  className={`flex items-center gap-6 transition-all duration-500 ${
                    isPending ? 'opacity-30' : 'opacity-100'
                  }`}
                >
                  <div className="relative">
                    <div
                      className={`w-12 h-12 rounded-full flex items-center justify-center transition-all duration-500 ${
                        isCompleted
                          ? 'bg-[#3D8B41] text-white'
                          : isCurrent
                          ? 'bg-[#e8702a]/15 text-[#e8702a] border-2 border-[#e8702a]'
                          : 'bg-lt-elevated text-lt-dim border border-lt-border'
                      }`}
                    >
                      {isCompleted ? (
                        <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
                        </svg>
                      ) : (
                        <span className="text-sm font-medium">{step.number}</span>
                      )}
                    </div>
                    {isCurrent && (
                      <div className="absolute inset-0 rounded-full border-2 border-[#e8702a] animate-ping" />
                    )}
                  </div>

                  <div className="flex-1">
                    <p
                      className={`text-sm font-medium transition-colors ${
                        isCompleted || isCurrent ? 'text-lt-text' : 'text-lt-dim'
                      }`}
                    >
                      {step.label}
                    </p>
                  </div>

                  {isCurrent && (
                    <div className="w-8 h-8">
                      <div className="w-full h-full border-2 border-[#e8702a]/30 border-t-[#e8702a] rounded-full animate-spin" />
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
};

export default Processing;
