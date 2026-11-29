export type ShelfZone = { x1: number; y1: number; x2: number; y2: number };
export type ShelfDivider = { leftY: number; rightY: number };
export type ShelfGeometry = {
  version: "confirmed-shelves-v1";
  imageWidth: number;
  imageHeight: number;
  zone: ShelfZone;
  dividers: ShelfDivider[];
  confirmed: boolean;
};

export const fullImageZone: ShelfZone = { x1: 0, y1: 0, x2: 1, y2: 1 };
export const gap = 0.003;
export const clamp = (value: number, min: number, max: number) =>
  Math.min(max, Math.max(min, value));

export function validGeometry(g: ShelfGeometry | null): g is ShelfGeometry {
  if (
    !g ||
    g.version !== "confirmed-shelves-v1" ||
    ![g.imageWidth, g.imageHeight].every(
      (value) => Number.isInteger(value) && value >= 1 && value <= 50000,
    ) ||
    g.dividers.length > 30
  )
    return false;
  const z = g.zone;
  if (
    ![z.x1, z.y1, z.x2, z.y2].every(
      (v) => Number.isFinite(v) && v >= 0 && v <= 1,
    ) ||
    z.x2 - z.x1 < 0.02 ||
    z.y2 - z.y1 < 0.02
  )
    return false;
  let left = z.y1,
    right = z.y1;
  for (const d of g.dividers) {
    if (
      ![d.leftY, d.rightY].every(Number.isFinite) ||
      Math.min(
        d.leftY - left,
        d.rightY - right,
        z.y2 - d.leftY,
        z.y2 - d.rightY,
      ) <
        0.002 - 1e-10
    )
      return false;
    left = d.leftY;
    right = d.rightY;
  }
  return true;
}
