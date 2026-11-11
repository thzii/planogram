import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import { useId, type InputHTMLAttributes } from "react";

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, "onChange"> & {
  label: string;
  onChange: (value: string) => void;
  error?: string;
  hint?: string;
};

export default function Field({
  label,
  onChange,
  error,
  hint,
  id,
  className = "",
  ...props
}: Props) {
  useI18n();
  const generatedId = useId();
  const inputId = id || generatedId;
  return (
    <div className={`ui-field ${className}`}>
      <label htmlFor={inputId}>
        {t(label)}
        {props.required && (
          <span className="ml-1 text-brand" aria-hidden="true">
            *
          </span>
        )}
      </label>
      <input
        {...props}
        id={inputId}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={Boolean(error)}
        aria-describedby={error || hint ? `${inputId}-help` : undefined}
      />
      {(error || hint) && (
        <p
          id={`${inputId}-help`}
          className={error ? "text-red-700" : "text-lt-muted"}
        >
          {t(error || hint || "")}
        </p>
      )}
    </div>
  );
}
