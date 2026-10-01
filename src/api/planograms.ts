import axiosClient from './axiosClient';
import type { Planogram, PlanogramProduct } from '../data/planograms';

export const fetchPlanograms = async (): Promise<Planogram[]> => {
  const response = await axiosClient.get('/planograms');
  return response.data.map((pg: any) => ({
    id: pg.planogramId,
    name: pg.name,
    aisle: pg.zoneName || 'Unknown Aisle', // mapping from zoneName
    category: 'Category', // The backend doesn't seem to expose category directly in PlanogramResponse
    rows: pg.layout?.rowCount || 3,
    columns: pg.layout?.columnCount || 8,
    totalProducts: pg.products?.length || 0,
    status: pg.status,
    products: pg.products?.map((p: any) => ({
      productId: p.productId,
      row: p.positionRow,
      column: p.positionColumn
    })) || []
  }));
};
