import { useI18n } from "../../../i18n/useI18n";
import { Link, useLocation } from "react-router-dom";
import { ArrowUpRight } from "lucide-react";
import type { ProductResponse } from "../../../api/products";
import ProductImage from "./ProductImage";
import RecognitionBadge from "./RecognitionBadge";
import type { RecognitionState } from "../hooks/useProducts";

export default function ProductCard({
  product,
  recognition,
  canManage,
}: {
  product: ProductResponse;
  recognition?: RecognitionState;
  canManage: boolean;
}) {
  const { t } = useI18n();
  const location = useLocation();
  const name = product.productName || t("Unnamed product");
  return (
    <article className="product-object">
      <div className="product-object-heading">
        <span
          className="product-object-category"
          title={product.categoryName || undefined}
        >
          {product.categoryName || t("Uncategorized")}
        </span>
        <span
          className="product-object-status"
          data-active={product.isActive === true}
        >
          <i aria-hidden="true" />
          {t(
            product.isActive === null
              ? "Unknown"
              : product.isActive
                ? "Active"
                : "Inactive",
          )}
        </span>
      </div>
      <ProductImage
        src={
          product.thumbnailUrl ||
          product.referenceImageUrl ||
          product.referenceImages?.[0]?.imageUrl
        }
        alt={name}
        className="product-object-image"
      />
      <div className="product-object-info">
        <p
          className="product-object-code"
          title={product.skuCode || product.productId}
        >
          {product.skuCode || product.productId}
        </p>
        <h2 title={name}>{name}</h2>
        {product.brandName && (
          <p className="product-object-brand">{product.brandName}</p>
        )}
      </div>
      <div className="product-object-footer">
        <RecognitionBadge state={recognition} />
        {canManage && (
          <Link
            state={{ returnTo: location.pathname + location.search }}
            aria-label={t("Manage product: {value0}", { value0: name })}
            to={`/products/${encodeURIComponent(product.productId)}/setup`}
            className="product-object-open"
          >
            {t("Manage Product")}
            <ArrowUpRight aria-hidden="true" />
          </Link>
        )}
      </div>
    </article>
  );
}
