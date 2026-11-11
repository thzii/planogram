import { useEffect, useRef, useState } from "react";
import { apiErrorMessage } from "../../../api/errors";
import { fetchStores, type StoreResponse } from "../../../api/stores";
import {
  assignUserStore,
  fetchUserStores,
  removeUserStore,
} from "../../../api/users";
import { t } from "../../../i18n/core";

type Snapshot = {
  identity: string;
  stores: StoreResponse[];
  assignedIds: Set<string>;
  error: string | null;
};
type SaveState = {
  identity: string;
  storeId: string | null;
  error: string | null;
  message: string;
};

export default function useStoreAssignments(userId: string) {
  const [snapshot, setSnapshot] = useState<Snapshot | null>(null);
  const [save, setSave] = useState<SaveState | null>(null);
  const [revision, setRevision] = useState(0);
  const request = useRef<AbortController | null>(null);
  const saving = useRef(false);
  const identity = JSON.stringify([userId, revision]);
  const loading = snapshot?.identity !== identity;
  const stores = loading ? [] : snapshot.stores;
  const assignedIds = loading ? new Set<string>() : snapshot.assignedIds;
  const loadError = loading ? null : snapshot.error;
  const currentSave = save?.identity === identity ? save : null;

  useEffect(() => {
    const controller = new AbortController();
    request.current = controller;
    Promise.all([
      fetchStores(controller.signal),
      fetchUserStores(userId, controller.signal),
    ])
      .then(([available, assigned]) => {
        if (!controller.signal.aborted)
          setSnapshot({
            identity,
            stores: available,
            assignedIds: new Set(assigned.map((store) => store.storeId)),
            error: null,
          });
      })
      .catch((error) => {
        if (!controller.signal.aborted)
          setSnapshot({
            identity,
            stores: [],
            assignedIds: new Set(),
            error: apiErrorMessage(
              error,
              t("Failed to load store assignments."),
            ),
          });
      });
    return () => controller.abort();
  }, [userId, identity]);

  const toggle = async (store: StoreResponse) => {
    const currentRequest = request.current;
    if (
      loading ||
      loadError ||
      saving.current ||
      !currentRequest ||
      currentRequest.signal.aborted
    )
      return;
    const removing = assignedIds.has(store.storeId);
    saving.current = true;
    setSave({ identity, storeId: store.storeId, error: null, message: "" });
    try {
      if (removing) await removeUserStore(userId, store.storeId);
      else await assignUserStore(userId, store.storeId);
      if (currentRequest.signal.aborted) return;
      setSnapshot((current) => {
        if (!current || current.identity !== identity) return current;
        const next = new Set(current.assignedIds);
        if (removing) next.delete(store.storeId);
        else next.add(store.storeId);
        return { ...current, assignedIds: next };
      });
      setSave({
        identity,
        storeId: null,
        error: null,
        message: removing ? "Store access removed." : "Store access granted.",
      });
    } catch (error) {
      if (!currentRequest.signal.aborted)
        setSave({
          identity,
          storeId: null,
          message: "",
          error: apiErrorMessage(
            error,
            t("Failed to update store assignment."),
          ),
        });
    } finally {
      saving.current = false;
    }
  };

  return {
    stores,
    assignedIds,
    loading,
    loadError,
    savingId: currentSave?.storeId ?? null,
    saveError: currentSave?.error ?? null,
    message: currentSave?.message ?? "",
    toggle,
    reload: () => setRevision((value) => value + 1),
  };
}
