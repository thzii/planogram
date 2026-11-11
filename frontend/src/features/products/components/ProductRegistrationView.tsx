import { Link } from "react-router-dom";
import { t } from "../../../i18n/core";
import ReferenceImages from "./ReferenceImages";
import ProductFields from "./ProductFields";
import ProgressStep from "./ProgressStep";
import type useProductEditor from "../hooks/useProductEditor";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import {
  AlertTriangle,
  CheckCircle2,
  ImagePlus,
  LoaderCircle,
  Save,
  Trash2,
  Upload,
} from "lucide-react";
import SectionLabel from "../../../components/SectionLabel";

type Props = ReturnType<typeof useProductEditor> & { returnTo: string };
export default function ProductRegistrationView({
  form,
  setForm,
  brands,
  categories,
  product,
  loading,
  catalogLoading,
  submitting,
  savingDetails,
  deleting,
  error,
  success,
  submitProduct,
  saveProductDetails,
  deletePermanently,
  images,
  embeddings,
  embeddingLoadErrors,
  selectedFiles,
  setSelectedFiles,
  uploading,
  refreshing,
  thumbnailBusy,
  retrying,
  disablingImage,
  uploadError,
  previewUrls,
  activeImages,
  readyCount,
  failedCount,
  unavailableCount,
  hasProcessing,
  embeddingProgress,
  recognitionLabel,
  chooseFiles,
  upload,
  selectThumbnail,
  disableImage,
  retry,
  returnTo,
}: Props) {
  if (loading)
    return (
      <div className="page-registerproduct min-h-[60vh] bg-lt-bg">
        <p role="status" className="pt-8 text-center text-lt-muted">
          {t("Loading Product registration...")}
        </p>
      </div>
    );

  return (
    <div className="page-registerproduct min-h-[60vh] bg-lt-bg ">
      <main className="pt-8 pb-20 px-5 max-w-6xl mx-auto">
        <div className="mt-6 mb-9">
          <SectionLabel className="mb-4">{t("Product Catalog")}</SectionLabel>
          <h1 className="font-space text-3xl sm:text-3xl font-semibold text-lt-text">
            {product ? t("Manage Product") : t("Register a new SKU")}
          </h1>
          <p className="mt-3 text-lt-muted max-w-2xl">
            {product
              ? t(
                  "Manage product details, active status, reference images and recognition readiness.",
                )
              : t(
                  "Enter Product details and reference images once. RetailVision will create the SKU, upload its images, and track embedding generation.",
                )}
          </p>
        </div>

        {error && (
          <Alert className="mb-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
            {error}
          </Alert>
        )}
        {success && (
          <Alert
            tone="success"
            className="mb-6 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700"
          >
            {success}
          </Alert>
        )}

        {!product ? (
          <form onSubmit={submitProduct} className="lt-card p-6 sm:p-8">
            <fieldset
              disabled={submitting || catalogLoading}
              className="disabled:opacity-70"
            >
              <div className="flex items-center gap-3 mb-6">
                <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                  1
                </span>
                <h2 className="text-xl font-medium text-lt-text">
                  {t("Product information")}
                </h2>
              </div>
              <ProductFields
                form={form}
                onChange={setForm}
                brands={brands}
                categories={categories}
              />

              <div className="mt-8 border-t border-lt-border pt-7">
                <div className="flex items-center gap-3 mb-3">
                  <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                    2
                  </span>
                  <h2 className="text-xl font-medium text-lt-text">
                    {t("Reference images ")}
                    <span className="text-red-500">*</span>
                  </h2>
                </div>
                <p className="text-sm text-lt-muted mb-5">
                  {t(
                    "Choose one or more clear Product images. PNG, JPEG, GIF, or BMP; maximum 1 MB per image.",
                  )}
                </p>
                <label className="block border-2 border-dashed border-lt-border rounded-2xl p-7 text-center cursor-pointer transition-colors hover:border-brand/50">
                  <ImagePlus className="w-8 h-8 text-brand mx-auto mb-3" />
                  <span className="text-lt-text font-medium">
                    {t("Choose reference images")}
                  </span>
                  <span className="block text-sm text-lt-muted mt-1">
                    {t("You can select multiple files")}
                  </span>
                  <input
                    className="sr-only"
                    type="file"
                    multiple
                    accept="image/png,image/jpeg,image/gif,image/bmp"
                    onChange={chooseFiles}
                  />
                </label>
                {selectedFiles.length > 0 && (
                  <div className="mt-5">
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                      {selectedFiles.map((file, index) => (
                        <div
                          key={`${file.name}-${file.lastModified}`}
                          className="product-upload-preview"
                        >
                          <img
                            src={previewUrls[index]}
                            alt={t("Preview {name}", { name: file.name })}
                            className="product-upload-photo"
                          />
                          <p className="mt-2 text-xs text-lt-muted truncate">
                            {file.name}
                          </p>
                        </div>
                      ))}
                    </div>
                    <Button
                      type="button"
                      onClick={() => setSelectedFiles([])}
                      className="mt-4 px-4 py-2.5 rounded-full border border-lt-border text-lt-muted"
                    >
                      {t("Clear images")}
                    </Button>
                  </div>
                )}
                {uploadError && (
                  <Alert className="mt-4 text-sm text-red-600">
                    {uploadError}
                  </Alert>
                )}
              </div>

              <Button
                type="submit"
                disabled={
                  submitting || catalogLoading || selectedFiles.length === 0
                }
                className="mt-7 inline-flex items-center gap-2 bg-brand hover:bg-brand-hover text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"
              >
                {submitting ? (
                  <>
                    <LoaderCircle className="w-4 h-4 animate-spin" />
                    {uploading
                      ? t("Uploading reference images...")
                      : t("Creating Product...")}
                  </>
                ) : (
                  <>
                    <Upload className="w-4 h-4" />
                    {t("Register Product")}
                  </>
                )}
              </Button>
              {selectedFiles.length === 0 && (
                <p className="mt-3 text-xs text-lt-muted">
                  {t(
                    "At least one reference image is required to register a recognition-ready SKU.",
                  )}
                </p>
              )}
            </fieldset>
          </form>
        ) : (
          <div className="space-y-6">
            <section className="lt-card p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div>
                <p className="text-xs uppercase tracking-[0.18em] text-lt-dim">
                  {product.skuCode}
                </p>
                <h2 className="text-2xl font-medium text-lt-text mt-1">
                  {product.productName}
                </h2>
                <p className="text-sm text-lt-muted mt-1">
                  {product.brandName || t("No brand")} ·{" "}
                  {product.categoryName || t("No category")}
                </p>
              </div>
              <div
                className={`inline-flex items-center gap-2 rounded-full px-4 py-2 text-sm font-medium ${product.isActive === false ? "bg-lt-elevated text-lt-muted" : readyCount === activeImages.length && readyCount > 0 ? "bg-green-100 text-green-700" : hasProcessing ? "bg-amber-100 text-amber-700" : "bg-lt-elevated text-lt-muted"}`}
              >
                {product.isActive !== false &&
                readyCount === activeImages.length &&
                readyCount > 0 ? (
                  <CheckCircle2 className="w-4 h-4" />
                ) : product.isActive !== false && hasProcessing ? (
                  <LoaderCircle className="w-4 h-4 animate-spin" />
                ) : (
                  <AlertTriangle className="w-4 h-4" />
                )}
                {recognitionLabel}
              </div>
            </section>

            <section
              className="lt-card p-6 sm:p-8"
              aria-label={t("Registration progress")}
            >
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3 mb-5">
                <div>
                  <SectionLabel className="mb-2">
                    {t("Registration Progress")}
                  </SectionLabel>
                  <h2 className="text-xl font-medium text-lt-text">
                    {t("Recognition setup")}
                  </h2>
                </div>
                <p className="text-sm font-medium text-lt-muted">
                  {recognitionLabel}
                </p>
              </div>
              <div className="grid sm:grid-cols-3 gap-3">
                <ProgressStep
                  label={t("Product created")}
                  detail={product.productId}
                  state="complete"
                />
                <ProgressStep
                  label={t("Images uploaded")}
                  detail={
                    uploading
                      ? t("Uploading...")
                      : activeImages.length > 0
                        ? `${activeImages.length} active image${activeImages.length === 1 ? "" : t("s")}`
                        : t("Waiting for images")
                  }
                  state={
                    uploading
                      ? "active"
                      : activeImages.length > 0
                        ? "complete"
                        : "pending"
                  }
                />
                <ProgressStep
                  label={t("Embeddings generated")}
                  detail={
                    activeImages.length > 0
                      ? `${readyCount}/${activeImages.length} READY${failedCount > 0 ? ` · ${failedCount} FAILED` : ""}${unavailableCount > 0 ? ` · ${unavailableCount} UNAVAILABLE` : ""}`
                      : t("Starts after upload")
                  }
                  state={
                    readyCount > 0 && readyCount === activeImages.length
                      ? "complete"
                      : hasProcessing
                        ? "active"
                        : failedCount > 0
                          ? "failed"
                          : "pending"
                  }
                />
              </div>
              {activeImages.length > 0 && (
                <div className="mt-5">
                  <div className="mb-2 flex items-center justify-between text-xs text-lt-muted">
                    <span>{t("Embedding progress")}</span>
                    <span>{embeddingProgress}%</span>
                  </div>
                  <div className="h-2.5 overflow-hidden rounded-full bg-lt-elevated">
                    <div
                      className={`h-full rounded-full transition-all duration-500 ${failedCount > 0 && !hasProcessing ? "bg-red-500" : "bg-brand"}`}
                      style={{ width: `${embeddingProgress}%` }}
                    />
                  </div>
                </div>
              )}
            </section>

            <form onSubmit={saveProductDetails} className="lt-card p-6 sm:p-8">
              <div className="flex items-center justify-between gap-4 mb-6">
                <div>
                  <SectionLabel className="mb-2">
                    {t("Product Details")}
                  </SectionLabel>
                  <h2 className="text-xl font-medium text-lt-text">
                    {t("Product information")}
                  </h2>
                </div>
                <span
                  className={`rounded-full px-3 py-1 text-[10px] font-semibold tracking-wider ${form.isActive ? "bg-green-100 text-green-700" : "bg-lt-elevated text-lt-muted"}`}
                >
                  {form.isActive ? t("ACTIVE") : t("INACTIVE")}
                </span>
              </div>
              <fieldset
                disabled={savingDetails || catalogLoading}
                className="disabled:opacity-70"
              >
                <ProductFields
                  form={form}
                  onChange={setForm}
                  brands={brands}
                  categories={categories}
                  showStatus
                />
                <Button
                  type="submit"
                  disabled={savingDetails || catalogLoading}
                  className="mt-7 inline-flex items-center gap-2 bg-brand hover:bg-brand-hover text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"
                >
                  <Save className="w-4 h-4" />
                  {savingDetails ? t("Saving Product...") : t("Save Product")}
                </Button>
              </fieldset>
            </form>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-3">
                <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                  2
                </span>
                <h2 className="text-xl font-medium text-lt-text">
                  {t("Reference images")}
                </h2>
              </div>
              <p className="text-sm text-lt-muted mb-6">
                {t(
                  "Choose multiple clear product images. PNG, JPEG, GIF, or BMP; maximum 1 MB per image. The Product remains available if an upload fails.",
                )}
              </p>
              {product.isActive === false && (
                <p className="mb-5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
                  {t(
                    "Reactivate this Product before uploading images or changing recognition settings.",
                  )}
                </p>
              )}
              <label
                className={`block border-2 border-dashed border-lt-border rounded-2xl p-7 text-center transition-colors ${product.isActive === false ? "cursor-not-allowed opacity-50" : "cursor-pointer hover:border-brand/50"}`}
              >
                <ImagePlus className="w-8 h-8 text-brand mx-auto mb-3" />
                <span className="text-lt-text font-medium">
                  {t("Choose reference images")}
                </span>
                <span className="block text-sm text-lt-muted mt-1">
                  {t("You can select multiple files")}
                </span>
                <input
                  disabled={product.isActive === false}
                  className="sr-only"
                  type="file"
                  multiple
                  accept="image/png,image/jpeg,image/gif,image/bmp"
                  onChange={chooseFiles}
                />
              </label>
              {selectedFiles.length > 0 && (
                <div className="mt-5">
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                    {selectedFiles.map((file, index) => (
                      <div
                        key={`${file.name}-${file.lastModified}`}
                        className="product-upload-preview"
                      >
                        <img
                          src={previewUrls[index]}
                          alt={t("Preview {name}", { name: file.name })}
                          className="product-upload-photo"
                        />
                        <p className="mt-2 text-xs text-lt-muted truncate">
                          {file.name}
                        </p>
                      </div>
                    ))}
                  </div>
                  <div className="flex gap-3 mt-4">
                    <Button
                      type="button"
                      disabled={uploading || product.isActive === false}
                      onClick={upload}
                      className="inline-flex items-center gap-2 bg-brand hover:bg-brand-hover text-white px-5 py-2.5 rounded-full font-medium disabled:opacity-40"
                    >
                      <Upload className="w-4 h-4" />
                      {uploading
                        ? t("Uploading...")
                        : t("Upload {value0} image{value1}", {
                            value0: selectedFiles.length,
                            value1: selectedFiles.length === 1 ? "" : "s",
                          })}
                    </Button>
                    <Button
                      type="button"
                      disabled={uploading}
                      onClick={() => setSelectedFiles([])}
                      className="px-4 py-2.5 rounded-full border border-lt-border text-lt-muted"
                    >
                      {t("Clear")}
                    </Button>
                  </div>
                </div>
              )}
              {uploadError && (
                <Alert className="mt-4 text-sm text-red-600">
                  {uploadError}
                </Alert>
              )}
            </section>

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center justify-between gap-4 mb-5">
                <div className="flex items-center gap-3">
                  <span className="w-8 h-8 rounded-full bg-brand text-white grid place-items-center font-semibold">
                    3
                  </span>
                  <h2 className="text-xl font-medium text-lt-text">
                    {t("Embedding lifecycle")}
                  </h2>
                </div>
                {refreshing && (
                  <span role="status" className="text-xs text-lt-muted">
                    {t("Refreshing...")}
                  </span>
                )}
              </div>
              {images.length === 0 ? (
                <p className="text-sm text-lt-muted">
                  {t(
                    "No reference images yet. Upload images above to start embedding generation.",
                  )}
                </p>
              ) : (
                <ReferenceImages
                  images={images}
                  embeddings={embeddings}
                  embeddingLoadErrors={embeddingLoadErrors}
                  inactive={product.isActive === false}
                  thumbnailBusy={thumbnailBusy}
                  retrying={retrying}
                  disablingImage={disablingImage}
                  selectThumbnail={selectThumbnail}
                  retry={retry}
                  disableImage={disableImage}
                />
              )}
            </section>

            <section className="rounded-2xl border border-red-200 bg-red-50 p-6 sm:p-8">
              <SectionLabel className="mb-2">{t("Danger Zone")}</SectionLabel>
              <h2 className="text-xl font-medium text-red-800">
                {t("Permanently delete Product")}
              </h2>
              <p className="mt-2 max-w-3xl text-sm text-red-700">
                {t(
                  "This permanently removes the product, its reference images and recognition data. Past inspection results are preserved. Products used by a planogram or still processing cannot be deleted.",
                )}
              </p>
              <Button
                type="button"
                disabled={deleting}
                onClick={deletePermanently}
                className="mt-5 inline-flex items-center gap-2 rounded-full bg-red-700 px-5 py-2.5 text-sm font-medium text-white hover:bg-red-800 disabled:opacity-40"
              >
                <Trash2 className="h-4 w-4" />
                {deleting
                  ? t("Deleting Product...")
                  : t("Delete Product permanently")}
              </Button>
            </section>

            <div className="flex flex-wrap items-center gap-4">
              <Link
                to={returnTo}
                className="bg-brand hover:bg-brand-hover text-white px-6 py-3 rounded-full font-medium"
              >
                {t("View Product in Catalog")}
              </Link>
              {readyCount === 0 && (
                <span className="text-sm text-lt-muted">
                  {t(
                    "Catalog will show Recognition Ready only after a real embedding reaches READY.",
                  )}
                </span>
              )}
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
