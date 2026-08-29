export interface DetectionResult {
  id: string;
  productId: string;
  productName: string;
  confidence: number;
  x: number;
  y: number;
  width: number;
  height: number;
  status: 'MATCHED' | 'MISPLACED' | 'UNKNOWN';
  expectedRow?: number;
  expectedColumn?: number;
  actualRow?: number;
  actualColumn?: number;
}

export interface Analysis {
  id: string;
  planogramId: string;
  planogramName: string;
  aisle: string;
  imageUrl: string;
  date: string;
  compliance: number;
  totalDetected: number;
  recognized: number;
  correctPosition: number;
  misplaced: number;
  missing: number;
  unknown: number;
  detections: DetectionResult[];
}

export const analyses: Analysis[] = [
  {
    id: 'AN-001',
    planogramId: 'PG-001',
    planogramName: 'Beverage Shelf',
    aisle: 'Aisle 03',
    imageUrl: '/images/base-terrain.jpg',
    date: 'Aug 23, 2026',
    compliance: 94.2,
    totalDetected: 18,
    recognized: 16,
    correctPosition: 17,
    misplaced: 1,
    missing: 2,
    unknown: 2,
    detections: [
      {
        id: 'D-001',
        productId: 'P-001',
        productName: 'Coca Cola 330ml',
        confidence: 0.974,
        x: 5,
        y: 10,
        width: 10,
        height: 15,
        status: 'MATCHED',
        expectedRow: 1,
        expectedColumn: 1,
        actualRow: 1,
        actualColumn: 1,
      },
      {
        id: 'D-002',
        productId: 'P-001',
        productName: 'Coca Cola 330ml',
        confidence: 0.968,
        x: 16,
        y: 10,
        width: 10,
        height: 15,
        status: 'MATCHED',
        expectedRow: 1,
        expectedColumn: 2,
        actualRow: 1,
        actualColumn: 2,
      },
      {
        id: 'D-003',
        productId: 'P-002',
        productName: 'Pepsi 330ml',
        confidence: 0.948,
        x: 28,
        y: 10,
        width: 10,
        height: 15,
        status: 'MISPLACED',
        expectedRow: 1,
        expectedColumn: 3,
        actualRow: 1,
        actualColumn: 4,
      },
      {
        id: 'D-004',
        productId: 'P-002',
        productName: 'Pepsi 330ml',
        confidence: 0.952,
        x: 40,
        y: 10,
        width: 10,
        height: 15,
        status: 'MATCHED',
        expectedRow: 1,
        expectedColumn: 4,
        actualRow: 1,
        actualColumn: 4,
      },
      {
        id: 'D-005',
        productId: 'P-011',
        productName: 'Unknown Product A',
        confidence: 0.0,
        x: 52,
        y: 10,
        width: 10,
        height: 15,
        status: 'UNKNOWN',
      },
    ],
  },
  {
    id: 'AN-002',
    planogramId: 'PG-002',
    planogramName: 'Snack Shelf',
    aisle: 'Aisle 07',
    imageUrl: '/images/base-terrain.jpg',
    date: 'Aug 22, 2026',
    compliance: 88.6,
    totalDetected: 12,
    recognized: 11,
    correctPosition: 10,
    misplaced: 2,
    missing: 1,
    unknown: 1,
    detections: [],
  },
  {
    id: 'AN-003',
    planogramId: 'PG-003',
    planogramName: 'Personal Care Shelf',
    aisle: 'Aisle 02',
    imageUrl: '/images/base-terrain.jpg',
    date: 'Aug 21, 2026',
    compliance: 97.1,
    totalDetected: 10,
    recognized: 10,
    correctPosition: 10,
    misplaced: 0,
    missing: 0,
    unknown: 0,
    detections: [],
  },
];
