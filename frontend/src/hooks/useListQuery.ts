import { useSearchParams } from "react-router-dom";
import type { PageQuery } from "../api/pagination";

const sizes = [10, 20, 50];
const sorts = ["newest", "oldest", "name", "name-desc"];
export default function useListQuery() {
  const [params, setParams] = useSearchParams();
  const rawPage = Number(params.get("page") || 0);
  const rawSize = Number(params.get("size") || 20);
  const query: PageQuery = {
    page:
      Number.isSafeInteger(rawPage) && rawPage >= 0 && rawPage <= 1000000
        ? rawPage
        : 0,
    size: sizes.includes(rawSize) ? rawSize : 20,
    search: params.get("search") || "",
    status: params.get("status") || "",
    storeId: params.get("storeId") || "",
    sort: sorts.includes(params.get("sort") || "")
      ? params.get("sort")!
      : "newest",
  };
  const update = (patch: Partial<PageQuery> & { tab?: string }) => {
    setParams(
      (current) => {
        const next = new URLSearchParams(current);
        const resetPage = Object.keys(patch).some((key) => key !== "page");
        if (resetPage) next.set("page", "0");
        for (const [key, value] of Object.entries(patch)) {
          if (value === "" || value === undefined) next.delete(key);
          else next.set(key, String(value));
        }
        return next;
      },
      { replace: patch.search !== undefined },
    );
  };
  return {
    query,
    update,
    key: JSON.stringify(query),
    tab: params.get("tab") || "organizations",
  };
}
