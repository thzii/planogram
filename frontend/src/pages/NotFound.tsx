import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import StateLayout from "../layouts/StateLayout";
export default function NotFound() {
  useI18n();
  return (
    <StateLayout
      code="404"
      title={t("This one isn’t on the shelf.")}
      description={t(
        "The address may have changed, or this page may no longer be here. Let’s get you back to a familiar place.",
      )}
      to="/"
      action={t("Back to the experience")}
    />
  );
}
