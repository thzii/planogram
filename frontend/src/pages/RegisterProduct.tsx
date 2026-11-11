import { useLocation, useParams } from "react-router-dom";
import { safeReturnTo, type ReturnLocation } from "../config/returnLocation";
import { useI18n } from "../i18n/useI18n";
import useProductEditor from "../features/products/hooks/useProductEditor";
import ProductRegistrationView from "../features/products/components/ProductRegistrationView";

export default function RegisterProduct() {
  useI18n();
  const { id } = useParams<{ id: string }>();
  const locationState = useLocation().state as ReturnLocation | null;
  const returnTo = safeReturnTo(locationState?.returnTo, "/products");
  const editor = useProductEditor(id, returnTo);
  return <ProductRegistrationView {...editor} returnTo={returnTo} />;
}
