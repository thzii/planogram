import { Languages } from "lucide-react";
import { useI18n } from "../../i18n/useI18n";

export default function LanguageSwitcher({
  compact = false,
}: {
  compact?: boolean;
}) {
  const { language, setLanguage, t } = useI18n();
  return (
    <label className="language-switcher">
      <Languages aria-hidden="true" />
      <span className="sr-only">{t("Language")}</span>
      <select
        aria-label={t("Language")}
        value={language}
        onChange={(event) =>
          setLanguage(event.target.value === "vi" ? "vi" : "en")
        }
      >
        <option value="vi">{compact ? "VI" : "Tiếng Việt"}</option>
        <option value="en">{compact ? "EN" : "English"}</option>
      </select>
    </label>
  );
}
