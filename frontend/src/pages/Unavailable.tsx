import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import StateLayout from "../layouts/StateLayout";
export default function Unavailable({ feature }: { feature: string }) {
  useI18n();
  return (
    <StateLayout
      code="—"
      title={t("{feature} isn’t available yet.", { feature: t(feature) })}
      description={t(
        "Use an account provisioned by your administrator to access your workspace.",
      )}
      to="/login"
      action={t("Back to sign in")}
    />
  );
}
