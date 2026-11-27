import { Search } from "lucide-react";
import { useEffect, useState } from "react";
import { useI18n } from "../../i18n/useI18n";

export default function ListTools({
  search,
  onSearch,
  sort,
  onSort,
  placeholder = "Search…",
  children,
}: {
  search: string;
  onSearch: (value: string) => void;
  sort: string;
  onSort: (value: string) => void;
  placeholder?: string;
  children?: React.ReactNode;
}) {
  const { t } = useI18n();
  const [edit, setEdit] = useState({ source: search, value: search });
  const draft = edit.source === search ? edit.value : search;
  useEffect(() => {
    if (draft === search) return;
    const timer = setTimeout(() => onSearch(draft), 300);
    return () => clearTimeout(timer);
  }, [draft, search, onSearch]);
  return (
    <div className="list-tools">
      <label className="list-search">
        <Search aria-hidden="true" />
        <span className="sr-only">{t(placeholder)}</span>
        <input
          type="search"
          aria-label={t(placeholder)}
          placeholder={t(placeholder)}
          value={draft}
          onChange={(event) =>
            setEdit({ source: search, value: event.target.value })
          }
        />
      </label>
      {children}
      <label className="list-sort">
        <span className="sr-only">{t("Sort by")}</span>
        <select
          aria-label={t("Sort by")}
          value={sort}
          onChange={(event) => onSort(event.target.value)}
        >
          <option value="newest">{t("Newest first")}</option>
          <option value="oldest">{t("Oldest first")}</option>
          <option value="name">{t("Name A–Z")}</option>
          <option value="name-desc">{t("Name Z–A")}</option>
        </select>
      </label>
    </div>
  );
}
