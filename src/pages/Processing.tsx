import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { analyzeShelf, getSessionStatus, saveSessionInput } from '../api/inspections';
import type { AnalysisInput } from '../api/inspections';
import { apiErrorMessage, logApiError } from '../api/errors';
import { isAxiosError } from 'axios';

const steps = [
  { number: '01', label: 'Waiting for persisted result (PENDING)' },
  { number: '02', label: 'Backend reports processing' },
  { number: '03', label: 'Result persisted' },
];

// Share the non-cancellable POST across effect replay/remounts. Aborting a POST
// cannot guarantee the backend has not already created its session.
let sessionCreation: { input: string; promise: Promise<string> } | null = null;

const getOrCreateSession = (input: string, data: AnalysisInput): Promise<string> => {
  if (data.sessionId) {
    saveSessionInput(data.sessionId, data);
    return Promise.resolve(data.sessionId);
  }
  if (sessionCreation?.input === input) return sessionCreation.promise;
  if (!data.storeId) throw new Error('Select a planogram with an assigned store before starting analysis.');

  const promise = analyzeShelf({
    planogramId: data.planogramId,
    originalImageUrl: data.imageUrl,
    storeId: data.storeId,
  }).then((response) => {
    if (typeof response.sessionId !== 'string' || !response.sessionId) {
      throw new Error('Analysis response is missing sessionId');
    }
    // Do not overwrite input from a newer Analyze action.
    if (localStorage.getItem('analysisData') === input) {
      localStorage.setItem('analysisData', JSON.stringify({ ...data, sessionId: response.sessionId }));
      saveSessionInput(response.sessionId, data);
    }
    return response.sessionId as string;
  });
  sessionCreation = { input, promise };
  return promise;
};

const Processing: React.FC = () => {
  const navigate = useNavigate();
  const [currentStep, setCurrentStep] = useState(0);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let disposed = false;
    let stopped = false;
    let pollTimeout: ReturnType<typeof setTimeout> | undefined;
    const controller = new AbortController();
    let activeInput: AnalysisInput | undefined;
    let activeSessionId: string | undefined;
    const isCurrent = () => {
      if (disposed || stopped || !activeInput) return false;
      try {
        const current: AnalysisInput = JSON.parse(localStorage.getItem('analysisData') || 'null');
        return current?.planogramId === activeInput.planogramId &&
          current?.imageUrl === activeInput.imageUrl &&
          (!current.sessionId || current.sessionId === activeSessionId);
      } catch {
        return false;
      }
    };
    const stop = () => {
      stopped = true;
      clearTimeout(pollTimeout);
      controller.abort();
    };

    const poll = async (sessionId: string) => {
      if (!isCurrent()) {
        stop();
        return;
      }
      try {
        const result = await getSessionStatus(sessionId, controller.signal);
        if (!isCurrent()) {
          stop();
          return;
        }
        if (result.sessionId !== sessionId) {
          stop();
          setError('The returned session does not match the requested analysis.');
          return;
        }
        setError(null);
        if (result.status === 'COMPLETED') {
          stop();
          setCurrentStep(steps.length - 1);
          navigate(`/results/${sessionId}`);
          return;
        }
        if (result.status === 'FAILED') {
          stop();
          setError(result.failureReason || 'Analysis failed. No failure description was provided.');
          return;
        }
        if (result.status !== 'PENDING' && result.status !== 'PROCESSING') {
          stop();
          setError(`Unsupported session status: ${result.status || 'Not provided'}`);
          return;
        }
        setCurrentStep(result.status === 'PROCESSING' ? 1 : 0);
      } catch (error) {
        if (!isCurrent()) {
          stop();
          return;
        }
        logApiError('Polling error', error);
        setError(apiErrorMessage(error, 'Failed to retrieve analysis status.'));
        if (isAxiosError(error) && [401, 403, 404].includes(error.response?.status ?? 0)) {
          stop();
          return;
        }
      }
      // Schedule only after the preceding request settles, so GETs cannot overlap.
      pollTimeout = setTimeout(() => { void poll(sessionId); }, 3000);
    };

    const initAnalysis = async () => {
      try {
        const dataStr = localStorage.getItem('analysisData');
        if (!dataStr) {
          stop();
          navigate('/analyze');
          return;
        }
        const data: AnalysisInput = JSON.parse(dataStr);
        if (!data?.planogramId || !data.imageUrl) throw new Error('Missing analysis input');
        activeInput = data;
        activeSessionId = data.sessionId;
        const sessionId = await getOrCreateSession(dataStr, data);
        activeSessionId = sessionId;
        if (!isCurrent()) {
          stop();
          return;
        }
        await poll(sessionId);

      } catch (e) {
        if (disposed || stopped || (activeInput && !isCurrent())) {
          stop();
          return;
        }
        stop();
        logApiError('Error starting analysis', e);
        setError(apiErrorMessage(e, 'Failed to start analysis.'));
      }
    };

    initAnalysis();

    return () => {
      disposed = true;
      stop();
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

          {error && <div className="lt-card p-5 mb-6">
            <p role="alert" className="text-sm text-red-600">{error}</p>
            <button onClick={() => navigate('/analyze')} className="mt-3 text-sm text-lt-text">Back to Analyze</button>
          </div>}

          <div className="space-y-6">
            {steps.map((step, index) => {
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
