import {
  useCallback,
  useEffect,
  useEffectEvent,
  useState,
  useSyncExternalStore,
  type SetStateAction,
} from "react";
import { apiErrorMessage } from "../api/errors";
import {
  fetchPage,
  type PageQuery,
  type PageResponse,
} from "../api/pagination";
import { getLanguage, subscribeLanguage, t } from "../i18n/core";

const emptyItems: never[] = [];
type Result<T> = {
  identity: string;
  data: PageResponse<T> | null;
  items: T[];
  error: string | null;
};

export default function usePagedCollection<T>(
  path: string,
  query: PageQuery,
  onPage?: (page: number) => void,
) {
  const [result, setResult] = useState<Result<T> | null>(null);
  const [revision, setRevision] = useState(0);
  const language = useSyncExternalStore(subscribeLanguage, getLanguage);
  const key = JSON.stringify(query);
  const identity = JSON.stringify([path, key, revision, language]);
  const loading = result?.identity !== identity;
  const reload = useCallback(() => setRevision((value) => value + 1), []);
  const setItems = useCallback((action: SetStateAction<T[]>) => {
    setResult((current) =>
      current
        ? {
            ...current,
            items:
              typeof action === "function" ? action(current.items) : action,
          }
        : current,
    );
  }, []);
  const correctPage = useEffectEvent((page: PageResponse<T>) => {
    const lastPage = Math.max(0, page.totalPages - 1);
    if (!onPage || page.page <= lastPage) return false;
    onPage(lastPage);
    return true;
  });

  useEffect(() => {
    const controller = new AbortController();
    fetchPage<T>(path, JSON.parse(key), controller.signal)
      .then((page) => {
        if (controller.signal.aborted || correctPage(page)) return;
        setResult({ identity, data: page, items: page.content, error: null });
      })
      .catch((cause) => {
        if (!controller.signal.aborted)
          setResult({
            identity,
            data: null,
            items: [],
            error: apiErrorMessage(
              cause,
              t("The list could not be loaded. Please try again."),
            ),
          });
      });
    return () => controller.abort();
  }, [path, key, identity]);

  return {
    data: loading ? null : result.data,
    items: loading ? emptyItems : result.items,
    error: loading ? null : result.error,
    setItems,
    loading,
    reload,
  };
}
