import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import type { BrandResponse, CategoryResponse } from "../../../api/products";
import type { ProductFormState } from "../productForm";
import Field from "../../../components/ui/Field";
import Switch from "../../../components/ui/Switch";

const controlClass =
  "mt-2 w-full rounded-lg border border-lt-border bg-white px-3 py-2.5 text-sm text-lt-text";
export default function ProductFields({
  form,
  onChange,
  brands,
  categories,
  showStatus = false,
}: {
  form: ProductFormState;
  onChange: (form: ProductFormState) => void;
  brands: BrandResponse[];
  categories: CategoryResponse[];
  showStatus?: boolean;
}) {
  useI18n();
  return (
    <div className="grid gap-5 text-sm text-lt-muted sm:grid-cols-2">
      <Field
        label={t("SKU Code")}
        required
        maxLength={150}
        value={form.skuCode}
        onChange={(skuCode) => onChange({ ...form, skuCode })}
        placeholder={t("e.g. SKU-COFFEE-250")}
      />
      <Field
        label={t("Product Name")}
        required
        maxLength={255}
        value={form.productName}
        onChange={(productName) => onChange({ ...form, productName })}
        placeholder={t("Product display name")}
      />
      <label className="text-[13px] font-medium text-slate-700">
        {t("Brand")}
        <select
          className={controlClass}
          value={form.brandId}
          onChange={(event) =>
            onChange({ ...form, brandId: event.target.value })
          }
        >
          <option value="">{t("No brand")}</option>
          {brands.map((brand) => (
            <option key={brand.brandId} value={brand.brandId}>
              {brand.brandName}
            </option>
          ))}
        </select>
      </label>
      <label className="text-[13px] font-medium text-slate-700">
        {t("Category")}
        <select
          className={controlClass}
          value={form.categoryId}
          onChange={(event) =>
            onChange({ ...form, categoryId: event.target.value })
          }
        >
          <option value="">{t("No category")}</option>
          {categories.map((category) => (
            <option key={category.categoryId} value={category.categoryId}>
              {category.categoryName}
            </option>
          ))}
        </select>
      </label>
      <Field
        label={t("Barcode")}
        maxLength={100}
        value={form.barcode}
        onChange={(barcode) => onChange({ ...form, barcode })}
        placeholder={t("Optional barcode")}
        className="sm:col-span-2"
      />
      <label className="text-[13px] font-medium text-slate-700 sm:col-span-2">
        {t("Description")}
        <textarea
          rows={4}
          className={controlClass}
          value={form.description}
          onChange={(event) =>
            onChange({ ...form, description: event.target.value })
          }
          placeholder={t("Optional product description")}
        />
      </label>
      {showStatus && (
        <Switch
          className="sm:col-span-2"
          label={t("Active Product")}
          description={t(
            "Inactive products stay in existing planograms and history. They are unavailable for new blocks and recognition.",
          )}
          checked={form.isActive}
          onChange={(checked) => onChange({ ...form, isActive: checked })}
        />
      )}
    </div>
  );
}
