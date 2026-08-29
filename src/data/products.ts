export interface Product {
  id: string;
  name: string;
  sku: string;
  category: string;
  status: 'KNOWN' | 'UNKNOWN';
  imageUrl?: string;
}

export const products: Product[] = [
  {
    id: 'P-001',
    name: 'Coca Cola 330ml',
    sku: 'CC-330',
    category: 'Beverage',
    status: 'KNOWN',
  },
  {
    id: 'P-002',
    name: 'Pepsi 330ml',
    sku: 'PS-330',
    category: 'Beverage',
    status: 'KNOWN',
  },
  {
    id: 'P-003',
    name: 'Sprite 330ml',
    sku: 'SP-330',
    category: 'Beverage',
    status: 'KNOWN',
  },
  {
    id: 'P-004',
    name: 'Fanta Orange 330ml',
    sku: 'FO-330',
    category: 'Beverage',
    status: 'KNOWN',
  },
  {
    id: 'P-005',
    name: 'Lays Classic 150g',
    sku: 'LC-150',
    category: 'Snack',
    status: 'KNOWN',
  },
  {
    id: 'P-006',
    name: 'Pringles Original 165g',
    sku: 'PO-165',
    category: 'Snack',
    status: 'KNOWN',
  },
  {
    id: 'P-007',
    name: 'Dove Chocolate 90g',
    sku: 'DC-90',
    category: 'Confectionery',
    status: 'KNOWN',
  },
  {
    id: 'P-008',
    name: 'Colgate Toothpaste 100ml',
    sku: 'CT-100',
    category: 'Personal Care',
    status: 'KNOWN',
  },
  {
    id: 'P-009',
    name: 'Nivea Body Lotion 250ml',
    sku: 'NL-250',
    category: 'Personal Care',
    status: 'KNOWN',
  },
  {
    id: 'P-010',
    name: 'Head & Shoulders Shampoo 400ml',
    sku: 'HS-400',
    category: 'Personal Care',
    status: 'KNOWN',
  },
  {
    id: 'P-011',
    name: 'Unknown Product A',
    sku: 'UNK-A',
    category: 'Unknown',
    status: 'UNKNOWN',
  },
  {
    id: 'P-012',
    name: 'Unknown Product B',
    sku: 'UNK-B',
    category: 'Unknown',
    status: 'UNKNOWN',
  },
];
