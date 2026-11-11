import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import React, { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import SectionLabel from "../components/SectionLabel";
import { getSessionStatus } from "../api/inspections";
import type { AnalysisInput, InspectionStatus } from "../api/inspections";
import {
  apiErrorMessage,
  logApiError,
  inspectionFailureMessage,
} from "../api/errors";

const readLegacySessionId = (): string | null => {
  try {
    const input: AnalysisInput | null = JSON.parse(
      localStorage.getItem("analysisData") || "null",
    );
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
  useI18n();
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
      setElapsedSeconds(
        Math.max(0, Math.floor((Date.now() - createdAt) / 1000)),
      );
    }, 1000);
    return () => window.clearInterval(timer);
  }, [createdAt]);

  useEffect(() => {
    if (!sessionId) {
      navigate("/analyze", { replace: true });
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
          setRequestError(
            t("The returned session does not match the requested Inspection."),
          );
          return;
        }
        if (
          !["PENDING", "PROCESSING", "COMPLETED", "FAILED"].includes(
            result.status,
          )
        ) {
          setRequestError(
            t("Unsupported Inspection status: {value0}.", {
              value0: result.status || "not provided",
            }),
          );
          return;
        }
        const nextStatus = result.status as InspectionStatus;
        setStatus(nextStatus);
        setFailureReason(nextStatus === "FAILED" ? result.failureReason : null);
        setRequestError(null);
        if (result.createdAt) {
          const timestamp = Date.parse(result.createdAt);
          if (!Number.isNaN(timestamp)) setCreatedAt(timestamp);
        }
        if (nextStatus === "COMPLETED") {
          navigate(`/results/${encodeURIComponent(sessionId)}`, {
            replace: true,
          });
          return;
        }
        if (nextStatus === "FAILED") return;
        pollTimer = setTimeout(() => {
          void poll();
        }, 3000);
      } catch (error) {
        if (disposed || controller.signal.aborted) return;
        logApiError("Inspection status polling failed", error);
        setRequestError(
          apiErrorMessage(error, t("Failed to retrieve Inspection status.")),
        );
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

  const pendingTooLong = status === "PENDING" && elapsedSeconds >= 60;
  const statusTitle =
    status === "PROCESSING"
      ? t("A closer look is in progress.")
      : status === "FAILED"
        ? t("Inspection failed")
        : t("Your shelf is next in line.");

  return (
    <div className="page-processing min-h-[60vh] bg-lt-bg ">
      <main className="flex min-h-[60vh] items-center justify-center px-5 py-24">
        <div className="w-full max-w-2xl">
          <SectionLabel className="mb-6 block text-center">
            {t("Inspection Session")}
          </SectionLabel>
          <h1 className="font-space text-3xl sm:text-3xl font-semibold text-lt-text text-center">
            {statusTitle}
          </h1>
          <p className="mt-4 text-center text-sm text-lt-muted break-all">
            {t("Session: ")}
            {sessionId || t("Unavailable")}
          </p>

          <div
            className={`processing-shelf ${status === "FAILED" ? "is-failed" : status === "PROCESSING" || status === "PENDING" ? "is-scanning" : ""}`}
            aria-hidden="true"
          >
            {Array.from({ length: 12 }, (_, index) => (
              <span key={index} />
            ))}
            <i />
          </div>
          <div className="lt-card mt-10 p-6">
            <div className="flex items-center justify-between gap-4">
              <div>
                <p className="text-xs uppercase tracking-[0.18em] text-lt-dim">
                  {t("Persisted status")}
                </p>
                <p
                  role="status"
                  className="mt-2 text-xl font-semibold text-lt-text"
                >
                  {status || (isChecking ? t("Loading...") : t("Unavailable"))}
                </p>
              </div>
              {(status === "PENDING" ||
                status === "PROCESSING" ||
                (!status && isChecking)) && (
                <div
                  className="h-9 w-9 rounded-full border-2 border-brand/30 border-t-brand animate-spin"
                  aria-hidden="true"
                />
              )}
            </div>
            <p className="mt-5 text-sm text-lt-muted">
              {t("Elapsed: ")}
              {formatElapsed(elapsedSeconds)}
            </p>
            {status === "PENDING" && (
              <p className="mt-2 text-sm text-lt-muted">
                {t(
                  "The request is queued. It will move to processing when the inspection worker starts.",
                )}
              </p>
            )}
            {status === "PROCESSING" && (
              <p className="mt-2 text-sm text-lt-muted">
                {t(
                  "Your image is being analyzed. You can leave this page and return through inspection history.",
                )}
              </p>
            )}
            {pendingTooLong && (
              <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
                {t(
                  "This Inspection has remained pending for more than one minute. It may still complete. Check the worker and Kafka services; the UI will not mark it failed automatically.",
                )}
              </div>
            )}
            {status === "FAILED" && (
              <div className="mt-5 rounded-xl border border-red-200 bg-red-50 p-4">
                <Alert className="text-sm text-red-700">
                  {inspectionFailureMessage(failureReason)}
                </Alert>
                <p className="mt-2 text-xs text-red-700">
                  {t(
                    "This terminal session will not be republished automatically. Start a new Inspection after correcting the problem.",
                  )}
                </p>
              </div>
            )}
            {requestError && (
              <div className="mt-5 rounded-xl border border-red-200 bg-red-50 p-4">
                <Alert className="text-sm text-red-700">{requestError}</Alert>
                <Button
                  type="button"
                  disabled={isChecking}
                  onClick={() => setPollRevision((value) => value + 1)}
                  className="mt-3 text-sm font-medium text-lt-text disabled:opacity-50"
                >
                  {isChecking
                    ? t("Checking...")
                    : t("Try loading status again")}
                </Button>
              </div>
            )}
            <div className="mt-6 flex flex-wrap gap-4 text-sm font-medium">
              {(status === "PENDING" || status === "PROCESSING") &&
                !requestError && (
                  <Button
                    type="button"
                    disabled={isChecking}
                    onClick={() => setPollRevision((value) => value + 1)}
                    className="text-lt-text disabled:opacity-50"
                  >
                    {t("Refresh now")}
                  </Button>
                )}
              <Link to="/history" className="text-lt-text">
                {t("Open History")}
              </Link>
              <Link to="/analyze" className="text-brand">
                {t("Start a new Inspection")}
              </Link>
            </div>
          </div>
        </div>
      </main>
    </div>
  );
};

export default Processing;
