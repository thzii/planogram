import React, { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { getSessionStatus } from '../api/inspections';
import type { AnalysisInput, InspectionStatus } from '../api/inspections';
import { apiErrorMessage, logApiError } from '../api/errors';

const readLegacySessionId = (): string | null => {
  try {
    const input: AnalysisInput | null = JSON.parse(localStorage.getItem('analysisData') || 'null');
    return input?.sessionId || null;
  } catch {
    return null;
  }
};

const formatElapsed = (seconds: number) => {
  const minutes = Math.floor(seconds / 60);
  const remainder = seconds % 60;
  return minutes > 0 ? `${minutes}m ${remainder}s` : `${remainder}s`;
};

const Processing: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const sessionId = useMemo(() => id || readLegacySessionId(), [id]);
  const [status, setStatus] = useState<InspectionStatus | null>(null);
  const [failureReason, setFailureReason] = useState<string | null>(null);
  const [requestError, setRequestError] = useState<string | null>(null);
  const [createdAt, setCreatedAt] = useState<number>(() => Date.now());
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const [isChecking, setIsChecking] = useState(false);
  const [pollRevision, setPollRevision] = useState(0);

  useEffect(() => {
    const timer = window.setInterval(() => {
      setElapsedSeconds(Math.max(0, Math.floor((Date.now() - createdAt) / 1000)));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [createdAt]);

  useEffect(() => {
    if (!sessionId) {
      navigate('/analyze', { replace: true });
      return;
    }

    let disposed = false;
    let pollTimer: ReturnType<typeof setTimeout> | undefined;
    const controller = new AbortController();

    const poll = async () => {
      if (disposed) return;
      setIsChecking(true);
      try {
        const result = await getSessionStatus(sessionId, controller.signal);
        if (disposed) return;
        if (result.sessionId !== sessionId) {
          setRequestError('The returned session does not match the requested Inspection.');
          return;
        }
        if (!['PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'].includes(result.status)) {
          setRequestError(`Unsupported Inspection status: ${result.status || 'not provided'}.`);
          return;
        }
        const nextStatus = result.status as InspectionStatus;
        setStatus(nextStatus);
        setFailureReason(nextStatus === 'FAILED' ? result.failureReason : null);
        setRequestError(null);
        if (result.createdAt) {
          const timestamp = Date.parse(result.createdAt);
          if (!Number.isNaN(timestamp)) setCreatedAt(timestamp);
        }
        if (nextStatus === 'COMPLETED') {
          navigate(`/results/${encodeURIComponent(sessionId)}`, { replace: true });
          return;
        }
        if (nextStatus === 'FAILED') return;
        pollTimer = setTimeout(() => { void poll(); }, 3000);
      } catch (error) {
        if (disposed || controller.signal.aborted) return;
        logApiError('Inspection status polling failed', error);
        setRequestError(apiErrorMessage(error, 'Failed to retrieve Inspection status.'));
      } finally {
        if (!disposed) setIsChecking(false);
      }
    };

    void poll();
    return () => {
      disposed = true;
      clearTimeout(pollTimer);
      controller.abort();
    };
  }, [navigate, pollRevision, sessionId]);

  const pendingTooLong = status === 'PENDING' && elapsedSeconds >= 60;
  const statusTitle = status === 'PROCESSING' ? 'Processing confirmed by backend' :
    status === 'FAILED' ? 'Inspection failed' : 'Waiting for the AI worker';

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />
      <main className="flex min-h-screen items-center justify-center px-5 py-24">
        <div className="w-full max-w-2xl">
          <SectionLabel className="mb-6 block text-center">Inspection Session</SectionLabel>
          <h1 className="font-space text-3xl sm:text-5xl font-semibold text-lt-text text-center">{statusTitle}</h1>
          <p className="mt-4 text-center text-sm text-lt-muted break-all">Session: {sessionId || 'Unavailable'}</p>

          <div className="lt-card mt-10 p-6">
            <div className="flex items-center justify-between gap-4">
              <div>
                <p className="text-xs uppercase tracking-[0.18em] text-lt-dim">Persisted status</p>
                <p role="status" className="mt-2 text-xl font-semibold text-lt-text">{status || (isChecking ? 'Loading...' : 'Unavailable')}</p>
              </div>
              {(status === 'PENDING' || status === 'PROCESSING' || (!status && isChecking)) &&
                <div className="h-9 w-9 rounded-full border-2 border-[#e8702a]/30 border-t-[#e8702a] animate-spin" aria-hidden="true" />}
            </div>
            <p className="mt-5 text-sm text-lt-muted">Elapsed: {formatElapsed(elapsedSeconds)}</p>
            {status === 'PENDING' && <p className="mt-2 text-sm text-lt-muted">The request is queued. This page does not display PROCESSING unless the backend persists that state.</p>}
            {status === 'PROCESSING' && <p className="mt-2 text-sm text-lt-muted">The backend has confirmed processing for this session.</p>}
            {pendingTooLong && <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
              This Inspection has remained pending for more than one minute. It may still complete. Check the worker and Kafka services; the UI will not mark it failed automatically.
            </div>}
            {status === 'FAILED' && <div className="mt-5 rounded-xl border border-red-200 bg-red-50 p-4">
              <p role="alert" className="text-sm text-red-700">{failureReason || 'The worker did not provide a failure description.'}</p>
              <p className="mt-2 text-xs text-red-700">This terminal session will not be republished automatically. Start a new Inspection after correcting the problem.</p>
            </div>}
            {requestError && <div className="mt-5 rounded-xl border border-red-200 bg-red-50 p-4">
              <p role="alert" className="text-sm text-red-700">{requestError}</p>
              <button type="button" disabled={isChecking} onClick={() => setPollRevision(value => value + 1)} className="mt-3 text-sm font-medium text-lt-text disabled:opacity-50">
                {isChecking ? 'Checking...' : 'Try loading status again'}
              </button>
            </div>}
            <div className="mt-6 flex flex-wrap gap-4 text-sm font-medium">
              {(status === 'PENDING' || status === 'PROCESSING') && !requestError &&
                <button type="button" disabled={isChecking} onClick={() => setPollRevision(value => value + 1)} className="text-lt-text disabled:opacity-50">Refresh now</button>}
              <Link to="/history" className="text-lt-text">Open History</Link>
              <Link to="/analyze" className="text-[#e8702a]">Start a new Inspection</Link>
            </div>
          </div>
        </div>
      </main>
    </div>
  );
};

export default Processing;
