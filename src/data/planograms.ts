export interface PlanogramProduct {
  planogramProductId: string;
  productId: string;
  skuCode: string | null;
  productName: string | null;
  referenceImageUrl: string | null;
  expectedQuantity: number | null;
  row: number | null;
  column: number | null;
}

export interface Planogram {
  id: string;
  name: string;
  aisle: string | null;
  category: string | null;
  rows: number;
  columns: number;
  totalProducts: number;
  products: PlanogramProduct[];
  status: string;
}
