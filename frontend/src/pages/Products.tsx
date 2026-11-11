import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import { useEffect, useRef } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { Plus, RefreshCw } from "lucide-react";
import { useAuth } from "../auth/authContext";
import { useFeedback } from "../components/feedback/feedbackContext";
import Alert from "../components/ui/Alert";
import Button from "../components/ui/Button";
import EmptyState from "../components/ui/EmptyState";
import PageHeader from "../components/ui/PageHeader";
import Skeleton from "../components/ui/Skeleton";
import Pagination from "../components/ui/Pagination";
import ListTools from "../components/ui/ListTools";
import ProductCard from "../features/products/components/ProductCard";
import useProducts from "../features/products/hooks/useProducts";
import useListQuery from "../hooks/useListQuery";

export default function Products() {
  useI18n();
  const { user } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const { notify } = useFeedback();
  const { query, update } = useListQuery();
  const { products, recognition, data, loading, error, reload } = useProducts(
    query,
    (page) => update({ page }),
  );
  const consumedNotice = useRef<string | null>(null);
  const notice = (location.state as { notice?: unknown } | null)?.notice;
  useEffect(() => {
    if (typeof notice !== "string" || consumedNotice.current === location.key)
      return;
    consumedNotice.current = location.key;
    notify(notice);
    navigate(location.pathname + location.search, {
      replace: true,
      state: null,
    });
  }, [
    notice,
    notify,
    navigate,
    location.pathname,
    location.search,
    location.key,
  ]);
  const canManage = user?.role === "ADMIN";
  const hasFilters = Boolean(query.search || query.status);
  return (
    <main className="mx-auto max-w-7xl px-5 pb-16 pt-8">
      <PageHeader
        eyebrow={t("Product management")}
        title={t("Product catalog")}
        description={t(
          "Keep your products organized and ready for shelf recognition.",
        )}
        actions={
          <>
            <Button
              type="button"
              variant="secondary"
              onClick={reload}
              disabled={loading}
              aria-label={t("Refresh products")}
            >
              <RefreshCw
                className={`h-4 w-4 ${loading ? "animate-spin" : ""}`}
              />
              <span className="hidden sm:inline">{t("Refresh")}</span>
            </Button>
            {canManage && (
              <Link
                to="/products/new"
                state={{ returnTo: location.pathname + location.search }}
                className="ui-link-button"
              >
                <Plus className="h-4 w-4" />
                {t("Add product")}
              </Link>
            )}
          </>
        }
      />
      <ListTools
        search={query.search || ""}
        onSearch={(search) => update({ search })}
        sort={query.sort || "newest"}
        onSort={(sort) => update({ sort })}
        placeholder={t("Search by product, SKU or category…")}
      >
        <div
          role="group"
          aria-label={t("Product status")}
          className="list-status"
        >
          {(["", "ACTIVE", "INACTIVE"] as const).map((status) => (
            <Button
              key={status}
              type="button"
              variant={query.status === status ? "primary" : "secondary"}
              aria-pressed={query.status === status}
              onClick={() => update({ status })}
            >
              {status === ""
                ? t("All products")
                : status === "ACTIVE"
                  ? t("Active")
                  : t("Inactive")}
            </Button>
          ))}
        </div>
      </ListTools>
      {error ? (
        <Alert>
          {error}
          <Button type="button" onClick={reload}>
            {t("Try again")}
          </Button>
        </Alert>
      ) : loading ? (
        <Skeleton />
      ) : (
        <>
          {products.length ? (
            <div className="product-collection">
              {products.map((product) => (
                <ProductCard
                  key={product.productId}
                  product={product}
                  recognition={recognition[product.productId]}
                  canManage={canManage}
                />
              ))}
            </div>
          ) : (
            <EmptyState
              title={
                hasFilters
                  ? t("No matching products")
                  : t("Build your product library")
              }
              description={
                hasFilters
                  ? t(
                      "Try another search or clear your filters to see more products.",
                    )
                  : t(
                      "Add your first product and reference images to prepare it for shelf recognition.",
                    )
              }
              action={
                hasFilters ? (
                  <Button
                    variant="secondary"
                    onClick={() => update({ search: "", status: "" })}
                  >
                    {t("Clear filters")}
                  </Button>
                ) : canManage ? (
                  <Link
                    to="/products/new"
                    state={{ returnTo: location.pathname + location.search }}
                    className="ui-link-button"
                  >
                    {t("Add first product")}
                  </Link>
                ) : undefined
              }
            />
          )}
        </>
      )}
      <Pagination
        data={data}
        loading={loading}
        onPage={(page) => update({ page })}
        onSize={(size) => update({ size })}
      />
    </main>
  );
}
