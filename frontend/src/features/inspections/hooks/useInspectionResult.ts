import { useEffect, useState } from "react";
import { t } from "../../../i18n/core";
import { apiErrorMessage } from "../../../api/errors";
import {
  getSessionStatus,
  readSessionInput,
  type AnalysisInput,
  type SessionResultResponse,
} from "../../../api/inspections";
import {
  fetchPlanogram,
  type PlanogramResponse,
} from "../../../api/planograms";
import { fetchProducts, type ProductResponse } from "../../../api/products";
import { fetchStores, type StoreResponse } from "../../../api/stores";

interface ResultData {
  session: SessionResultResponse;
  submitted: AnalysisInput | null;
}
export default function useInspectionResult(
  id: string | undefined,
  onSessionLoaded: () => void,
) {
  const [result, setResult] = useState<ResultData | null>(null);
  const [planogram, setPlanogram] = useState<PlanogramResponse | null>(null);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [store, setStore] = useState<StoreResponse | null>(null);
  const [metadataError, setMetadataError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadedId, setLoadedId] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const fetchResult = async () => {
      try {
        if (!id) throw new Error(t("Missing session ID"));
        const session = await getSessionStatus(id, controller.signal);
        if (controller.signal.aborted) return;
        if (session.sessionId !== id)
          throw new Error(
            t("Result session ID does not match the requested session"),
          );
        setError(null);
        setPlanogram(null);
        setProducts([]);
        setStore(null);
        setMetadataError(null);
        onSessionLoaded();
        const submitted = readSessionInput(id);
        setResult({ session, submitted });
        if (session.status !== "COMPLETED") return;

        // Optional metadata must not prevent the authoritative session from displaying.
        // Snapshot-v1 sessions must never be reinterpreted with current catalog metadata.
        if (!session.inspectionSnapshot)
          void fetchProducts(controller.signal)
            .then((data) => {
              if (!controller.signal.aborted) setProducts(data);
            })
            .catch((err) => {
              if (!controller.signal.aborted)
                setMetadataError(
                  apiErrorMessage(err, t("Product metadata is unavailable.")),
                );
            });
        if (!session.inspectionSnapshot && session.context?.storeID) {
          void fetchStores(controller.signal)
            .then((data) => {
              if (!controller.signal.aborted)
                setStore(
                  data.find(
                    (item) => item.storeId === session.context?.storeID,
                  ) ?? null,
                );
            })
            .catch((err) => {
              if (!controller.signal.aborted)
                setMetadataError(
                  apiErrorMessage(err, t("Store metadata is unavailable.")),
                );
            });
        }
        if (!session.inspectionSnapshot && session.context?.planogramID) {
          void fetchPlanogram(session.context.planogramID, controller.signal)
            .then((data) => {
              if (!controller.signal.aborted) setPlanogram(data);
            })
            .catch((err) => {
              if (!controller.signal.aborted)
                setMetadataError(
                  apiErrorMessage(err, t("Planogram metadata is unavailable.")),
                );
            });
        }
      } catch (err) {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(
              err,
              t("Failed to load the requested analysis session."),
            ),
          );
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setLoadedId(id);
        }
      }
    };
    void fetchResult();
    return () => controller.abort();
  }, [id, revision, onSessionLoaded]);

  useEffect(() => {
    if (
      loadedId !== id ||
      (result?.session.status !== "PENDING" &&
        result?.session.status !== "PROCESSING")
    )
      return;
    const timer = window.setTimeout(
      () => setRevision((value) => value + 1),
      2500,
    );
    return () => window.clearTimeout(timer);
  }, [id, loadedId, result?.session.status]);

  const refresh = () => {
    setLoading(true);
    setRevision((value) => value + 1);
  };

  return {
    result,
    planogram,
    products,
    store,
    metadataError,
    loading,
    loadedId,
    error,
    refresh,
  };
}
