import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import StateLayout from "../layouts/StateLayout";
export default function NotFound() {
  useI18n();
  return (
    <StateLayout
      code="404"
      title={t("Page not found")}
      to="/"
      action={t("Home")}
    />
  );
}
