import { Eye, Save } from "lucide-react";
import Alert from "../../../components/ui/Alert";
import Button from "../../../components/ui/Button";
import { t } from "../../../i18n/core";
import type usePlanogramEditor from "../hooks/usePlanogramEditor";
import PlanogramInformation from "./PlanogramInformation";
import PlanogramPolicyEditor from "./PlanogramPolicyEditor";
import PlanogramShelfEditor from "./PlanogramShelfEditor";
import ShelfPreview from "./ShelfPreview";

type Props = ReturnType<typeof usePlanogramEditor> & { editing: boolean };
export default function PlanogramEditor({
  stores,
  products,
  policy,
  setPolicy,
  info,
  setInfo,
  status,
  rows,
  setRows,
  loading,
  submitting,
  error,
  success,
  updateRow,
  addBlock,
  updateBlock,
  removeBlock,
  moveWithinRow,
  moveBetweenRows,
  removeRow,
  submit,
  editing,
}: Props) {
  if (loading)
    return (
      <div className="page-createplanogram min-h-[60vh] bg-lt-bg">
        <p role="status" className="pt-8 text-center text-lt-muted">
          {t("Loading Planogram Builder...")}
        </p>
      </div>
    );

  return (
    <div className="page-createplanogram min-h-[60vh] bg-lt-bg ">
      <main className="pt-8 pb-20 px-5 max-w-7xl mx-auto">
        <h1 className="font-space text-3xl sm:text-3xl font-semibold text-lt-text mb-2">
          {editing ? t("Edit Planogram") : t("Create Planogram")}
        </h1>

        {error && (
          <Alert className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-red-700">
            {error}
          </Alert>
        )}
        {success && (
          <Alert
            tone="success"
            className="mb-5 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-green-700"
          >
            {success}
          </Alert>
        )}

        <form onSubmit={submit}>
          <fieldset
            disabled={submitting}
            className="min-w-0 space-y-6 disabled:opacity-70"
          >
            <PlanogramInformation
              stores={stores}
              info={info}
              setInfo={setInfo}
              status={status}
            />

            <PlanogramPolicyEditor
              products={products}
              policy={policy}
              setPolicy={setPolicy}
            />
            <PlanogramShelfEditor
              products={products}
              rows={rows}
              setRows={setRows}
              updateRow={updateRow}
              addBlock={addBlock}
              updateBlock={updateBlock}
              removeBlock={removeBlock}
              moveWithinRow={moveWithinRow}
              moveBetweenRows={moveBetweenRows}
              removeRow={removeRow}
            />

            <section className="lt-card p-6 sm:p-8">
              <div className="flex items-center gap-3 mb-5">
                <Eye className="w-5 h-5 text-brand" />
                <h2 className="text-xl font-medium text-lt-text">
                  {t("Preview")}
                </h2>
              </div>
              <ShelfPreview rows={rows} />
            </section>

            <div className="flex flex-wrap items-center gap-4">
              <Button
                type="submit"
                disabled={stores.length === 0 || submitting}
                className="inline-flex items-center gap-2 bg-brand hover:bg-brand-hover text-white px-6 py-3 rounded-full font-medium disabled:opacity-40"
              >
                <Save className="w-4 h-4" />
                {submitting
                  ? t("Saving Planogram...")
                  : editing
                    ? t("Save Changes")
                    : t("Create Planogram")}
              </Button>
              <span className="text-sm text-lt-muted">
                {rows.length} {t("shelf")}
                {rows.length === 1 ? "" : t("s")} ·{" "}
                {rows.reduce((sum, row) => sum + row.blocks.length, 0)}{" "}
                {t("block")}
                {rows.reduce((sum, row) => sum + row.blocks.length, 0) === 1
                  ? ""
                  : t("s")}
              </span>
            </div>
          </fieldset>
        </form>
      </main>
    </div>
  );
}

export { default as ShelfPreview } from "./ShelfPreview";
