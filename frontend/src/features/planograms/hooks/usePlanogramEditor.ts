import { useEffect, useRef, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { apiErrorMessage } from "../../../api/errors";
import {
  createPlanogram,
  defaultCompliancePolicy,
  fetchPlanogram,
  updatePlanogram,
  type PlanogramRequest,
  type PlanogramResponse,
} from "../../../api/planograms";
import { fetchProducts, type ProductResponse } from "../../../api/products";
import { fetchStores, type StoreResponse } from "../../../api/stores";
import {
  safeReturnTo,
  type ReturnLocation,
} from "../../../config/returnLocation";
import { t } from "../../../i18n/core";
import {
  buildPlanogramRequest,
  hydrateRows,
  newRow,
  type ShelfBlock,
  type ShelfRow,
} from "../editor/model";

export default function usePlanogramEditor(
  id: string | undefined,
  returnLocation: ReturnLocation | null,
) {
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [policy, setPolicy] = useState(defaultCompliancePolicy);
  const [source, setSource] = useState<PlanogramResponse | null>(null);
  const [info, setInfo] = useState({
    code: "",
    name: "",
    description: "",
    storeId: "",
    zoneCode: "",
    zoneName: "",
    validFrom: "",
    validTo: "",
  });
  const [status, setStatus] = useState<PlanogramRequest["status"]>("DRAFT");
  const [rows, setRows] = useState<ShelfRow[]>([newRow()]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const submission = useRef<AbortController | null>(null);

  useEffect(() => () => submission.current?.abort(), []);

  useEffect(() => {
    const controller = new AbortController();
    const planogramRequest = id
      ? fetchPlanogram(id, controller.signal)
      : Promise.resolve(null);
    Promise.all([
      fetchStores(controller.signal),
      fetchProducts(controller.signal),
      planogramRequest,
    ])
      .then(([storeData, productData, planogram]) => {
        if (controller.signal.aborted) return;
        const activeProducts = productData.filter(
          (product) => product.isActive !== false,
        );
        setStores(storeData.filter((store) => store.isActive !== false));
        setProducts(activeProducts);
        if (planogram) {
          setSource(planogram);
          setPolicy(planogram.compliancePolicy ?? defaultCompliancePolicy());
          setInfo({
            code: planogram.code ?? "",
            name: planogram.name ?? "",
            description: planogram.description ?? "",
            storeId: planogram.storeId ?? "",
            zoneCode: planogram.zoneCode ?? "",
            zoneName: planogram.zoneName ?? "",
            validFrom: planogram.validFrom ?? "",
            validTo: planogram.validTo ?? "",
          });
          setStatus(planogram.status as PlanogramRequest["status"]);
          setRows(hydrateRows(planogram, activeProducts));
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted)
          setError(
            apiErrorMessage(err, t("Failed to load Planogram Builder data.")),
          );
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [id]);

  const updateRow = (rowId: string, updater: (row: ShelfRow) => ShelfRow) => {
    setRows((current) =>
      current.map((row) => (row.rowId === rowId ? updater(row) : row)),
    );
  };

  const addBlock = (rowId: string) => {
    setError(null);
    updateRow(rowId, (row) => {
      const product = products.find(
        (item) => item.productId === row.selectedProductId,
      );
      if (!product) return row;
      return {
        ...row,
        selectedProductId: "",
        blocks: [
          ...row.blocks,
          {
            blockId: crypto.randomUUID(),
            product,
            expectedQuantity: "1",
            expectedPosition: "",
          },
        ],
      };
    });
  };

  const updateBlock = (
    rowId: string,
    blockId: string,
    patch: Partial<
      Pick<
        ShelfBlock,
        "expectedQuantity" | "expectedPosition" | "adjacentToNext"
      >
    >,
  ) => {
    updateRow(rowId, (row) => ({
      ...row,
      blocks: row.blocks.map((block) =>
        block.blockId === blockId ? { ...block, ...patch } : block,
      ),
    }));
  };

  const removeBlock = (rowId: string, blockId: string) => {
    updateRow(rowId, (row) => ({
      ...row,
      blocks: row.blocks.filter((block) => block.blockId !== blockId),
    }));
  };

  const moveWithinRow = (
    rowId: string,
    blockIndex: number,
    direction: -1 | 1,
  ) => {
    updateRow(rowId, (row) => {
      const target = blockIndex + direction;
      if (target < 0 || target >= row.blocks.length) return row;
      const blocks = [...row.blocks];
      [blocks[blockIndex], blocks[target]] = [
        blocks[target],
        blocks[blockIndex],
      ];
      return { ...row, blocks };
    });
  };

  const moveBetweenRows = (
    rowIndex: number,
    blockIndex: number,
    direction: -1 | 1,
  ) => {
    const targetRow = rowIndex + direction;
    if (targetRow < 0 || targetRow >= rows.length) return;
    setRows((current) => {
      const next = current.map((row) => ({ ...row, blocks: [...row.blocks] }));
      const [block] = next[rowIndex].blocks.splice(blockIndex, 1);
      next[targetRow].blocks.push(block);
      return next;
    });
  };

  const removeRow = (rowIndex: number) => {
    if (rows.length === 1)
      return setError(t("A Planogram must contain at least one shelf."));
    if (rows[rowIndex].blocks.length > 0)
      return setError(
        t("Remove or move all SKU blocks before deleting this shelf."),
      );
    setRows((current) => current.filter((_, index) => index !== rowIndex));
    setError(null);
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submission.current) return;
    setError(null);
    setSuccess(null);
    let request: PlanogramRequest;
    try {
      request = buildPlanogramRequest(
        info,
        status,
        rows,
        stores,
        source,
        policy,
      );
    } catch (err) {
      setError(
        err instanceof Error ? err.message : t("Check the Planogram values."),
      );
      return;
    }

    const controller = new AbortController();
    submission.current = controller;
    setSubmitting(true);
    try {
      const planogramId = id
        ? (await updatePlanogram(id, request, controller.signal)).planogramId
        : await createPlanogram(request, controller.signal);
      if (!controller.signal.aborted) {
        setSuccess(editing ? t("Planogram updated.") : t("Planogram created."));
        navigate(`/planograms/${encodeURIComponent(planogramId)}`, {
          state: returnLocation?.returnState ?? {
            returnTo: safeReturnTo(returnLocation?.returnTo, "/planograms"),
          },
        });
      }
    } catch (err) {
      if (!controller.signal.aborted)
        setError(
          apiErrorMessage(
            err,
            t("Failed to {value0} Planogram. No success was reported.", {
              value0: editing ? "update" : "create",
            }),
          ),
        );
    } finally {
      submission.current = null;
      if (!controller.signal.aborted) setSubmitting(false);
    }
  };

  return {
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
  };
}
