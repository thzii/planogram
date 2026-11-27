import { Eye, EyeOff } from "lucide-react";
import { useState, type ComponentProps } from "react";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import Field from "./Field";
export default function PasswordField(
  props: Omit<ComponentProps<typeof Field>, "type">,
) {
  useI18n();
  const [visible, setVisible] = useState(false);
  return (
    <div className="password-field">
      <Field {...props} type={visible ? "text" : "password"} />
      <button
        type="button"
        aria-label={`${visible ? t("Hide") : t("Show")} ${props.label.toLowerCase()}`}
        aria-pressed={visible}
        onClick={() => setVisible((value) => !value)}
      >
        {visible ? <EyeOff /> : <Eye />}
      </button>
    </div>
  );
}
