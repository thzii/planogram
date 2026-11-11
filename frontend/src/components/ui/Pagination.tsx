import { ChevronLeft, ChevronRight } from "lucide-react";
import { useI18n } from "../../i18n/useI18n";
import type { PageResponse } from "../../api/pagination";
import Button from "./Button";

export default function Pagination({
  data,
  loading = false,
  onPage,
  onSize,
}: {
  data: Pick<
    PageResponse<unknown>,
    "page" | "size" | "totalElements" | "totalPages"
  > | null;
  loading?: boolean;
  onPage: (page: number) => void;
  onSize: (size: number) => void;
}) {
  const { t, locale } = useI18n();
  if (!data) return null;
  const { page, size, totalElements: total, totalPages } = data;
  const number = (value: number) => value.toLocaleString(locale);
  const from = total === 0 ? 0 : page * size + 1;
  const to = Math.min((page + 1) * size, total);
  const pages = [...new Set([0, page - 1, page, page + 1, totalPages - 1])]
    .filter((value) => value >= 0 && value < totalPages)
    .sort((a, b) => a - b);
  return (
    <nav
      className="pagination"
      aria-label={t("Pagination")}
      aria-busy={loading}
    >
      <p aria-live="polite">
        {t("Showing {from}–{to} of {total}", {
          from: number(from),
          to: number(to),
          total: number(total),
        })}
      </p>
      <label className="pagination-size">
        {t("Per page")}
        <select
          aria-label={t("Items per page")}
          value={size}
          disabled={loading}
          onChange={(event) => onSize(Number(event.target.value))}
        >
          {[10, 20, 50].map((value) => (
            <option key={value} value={value}>
              {value}
            </option>
          ))}
        </select>
      </label>
      {totalPages > 1 && (
        <div className="pagination-pages">
          <Button
            variant="secondary"
            disabled={loading || page === 0}
            onClick={() => onPage(page - 1)}
            aria-label={t("Previous page")}
          >
            <ChevronLeft />
          </Button>
          {pages.map((value, index) => (
            <span key={value} className="pagination-step">
              {index > 0 && value > pages[index - 1] + 1 && (
                <span aria-hidden="true">…</span>
              )}
              <Button
                variant={value === page ? "primary" : "secondary"}
                disabled={loading}
                aria-current={value === page ? "page" : undefined}
                aria-label={t("Page {page}", { page: value + 1 })}
                onClick={() => onPage(value)}
              >
                {value + 1}
              </Button>
            </span>
          ))}
          <Button
            variant="secondary"
            disabled={loading || page + 1 >= totalPages}
            onClick={() => onPage(page + 1)}
            aria-label={t("Next page")}
          >
            <ChevronRight />
          </Button>
        </div>
      )}
    </nav>
  );
}
