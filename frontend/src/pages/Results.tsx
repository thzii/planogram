import { useParams } from "react-router-dom";
import InspectionResultView from "../features/inspections/components/InspectionResultView";

export default function Results() {
  const { id } = useParams<{ id: string }>();
  return <InspectionResultView id={id} />;
}
