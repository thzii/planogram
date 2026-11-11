import type { PlanogramStatus } from "../../api/planograms";
export const lifecycleTransitions: Record<
  PlanogramStatus,
  readonly PlanogramStatus[]
> = {
  DRAFT: ["ACTIVE", "INACTIVE"],
  ACTIVE: ["INACTIVE", "EXPIRED"],
  INACTIVE: ["DRAFT", "ACTIVE"],
  EXPIRED: ["DRAFT"],
};
