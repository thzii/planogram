import { useLocation, useParams } from "react-router-dom";
import { type ReturnLocation } from "../config/returnLocation";
import PlanogramEditor from "../features/planograms/components/PlanogramEditor";
import usePlanogramEditor from "../features/planograms/hooks/usePlanogramEditor";
import { useI18n } from "../i18n/useI18n";

export default function CreatePlanogram() {
  useI18n();
  const { id } = useParams<{ id: string }>();
  const locationState = useLocation().state as ReturnLocation | null;
  const editor = usePlanogramEditor(id, locationState);
  return <PlanogramEditor {...editor} editing={Boolean(id)} />;
}
