export interface PlanogramProduct {
  productId: string;
  row: number;
  column: number;
}

export interface Planogram {
  id: string;
  name: string;
  aisle: string;
  category: string;
  rows: number;
  columns: number;
  totalProducts: number;
  products: PlanogramProduct[];
  status: 'ACTIVE' | 'DRAFT';
}

export const planograms: Planogram[] = [
  {
    id: 'PG-001',
    name: 'Beverage Shelf',
    aisle: 'Aisle 03',
    category: 'Beverage',
    rows: 3,
    columns: 8,
    totalProducts: 24,
    status: 'ACTIVE',
    products: [
      { productId: 'P-001', row: 1, column: 1 },
      { productId: 'P-001', row: 1, column: 2 },
      { productId: 'P-002', row: 1, column: 3 },
      { productId: 'P-002', row: 1, column: 4 },
      { productId: 'P-003', row: 1, column: 5 },
      { productId: 'P-003', row: 1, column: 6 },
      { productId: 'P-004', row: 1, column: 7 },
      { productId: 'P-004', row: 1, column: 8 },
      { productId: 'P-001', row: 2, column: 1 },
      { productId: 'P-001', row: 2, column: 2 },
      { productId: 'P-002', row: 2, column: 3 },
      { productId: 'P-002', row: 2, column: 4 },
      { productId: 'P-003', row: 2, column: 5 },
      { productId: 'P-003', row: 2, column: 6 },
      { productId: 'P-004', row: 2, column: 7 },
      { productId: 'P-004', row: 2, column: 8 },
      { productId: 'P-001', row: 3, column: 1 },
      { productId: 'P-001', row: 3, column: 2 },
      { productId: 'P-002', row: 3, column: 3 },
      { productId: 'P-002', row: 3, column: 4 },
      { productId: 'P-003', row: 3, column: 5 },
      { productId: 'P-003', row: 3, column: 6 },
      { productId: 'P-004', row: 3, column: 7 },
      { productId: 'P-004', row: 3, column: 8 },
    ],
  },
  {
    id: 'PG-002',
    name: 'Snack Shelf',
    aisle: 'Aisle 07',
    category: 'Snack',
    rows: 2,
    columns: 6,
    totalProducts: 12,
    status: 'ACTIVE',
    products: [
      { productId: 'P-005', row: 1, column: 1 },
      { productId: 'P-005', row: 1, column: 2 },
      { productId: 'P-006', row: 1, column: 3 },
      { productId: 'P-006', row: 1, column: 4 },
      { productId: 'P-005', row: 1, column: 5 },
      { productId: 'P-005', row: 1, column: 6 },
      { productId: 'P-006', row: 2, column: 1 },
      { productId: 'P-006', row: 2, column: 2 },
      { productId: 'P-005', row: 2, column: 3 },
      { productId: 'P-005', row: 2, column: 4 },
      { productId: 'P-006', row: 2, column: 5 },
      { productId: 'P-006', row: 2, column: 6 },
    ],
  },
  {
    id: 'PG-003',
    name: 'Personal Care Shelf',
    aisle: 'Aisle 02',
    category: 'Personal Care',
    rows: 2,
    columns: 5,
    totalProducts: 10,
    status: 'ACTIVE',
    products: [
      { productId: 'P-008', row: 1, column: 1 },
      { productId: 'P-008', row: 1, column: 2 },
      { productId: 'P-009', row: 1, column: 3 },
      { productId: 'P-009', row: 1, column: 4 },
      { productId: 'P-010', row: 1, column: 5 },
      { productId: 'P-008', row: 2, column: 1 },
      { productId: 'P-008', row: 2, column: 2 },
      { productId: 'P-009', row: 2, column: 3 },
      { productId: 'P-009', row: 2, column: 4 },
      { productId: 'P-010', row: 2, column: 5 },
    ],
  },
];
