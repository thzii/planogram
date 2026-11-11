import { useId, type InputHTMLAttributes, type ReactNode } from "react";

type Props = Omit<
  InputHTMLAttributes<HTMLInputElement>,
  "type" | "onChange" | "role"
> & {
  label: ReactNode;
  description?: ReactNode;
  onChange: (checked: boolean) => void;
};

export default function Switch({
  label,
  description,
  onChange,
  id,
  className = "",
  ...props
}: Props) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  return (
    <label
      className={`ui-choice ui-switch ${className}`}
      data-disabled={Boolean(props.disabled)}
      htmlFor={inputId}
    >
      <span className="ui-choice-content">
        <span className="ui-choice-label" id={`${inputId}-label`}>
          {label}
        </span>
        {description && (
          <span className="ui-choice-description" id={`${inputId}-description`}>
            {description}
          </span>
        )}
      </span>
      <input
        {...props}
        id={inputId}
        type="checkbox"
        role="switch"
        onChange={(event) => onChange(event.target.checked)}
        aria-labelledby={`${inputId}-label`}
        aria-describedby={description ? `${inputId}-description` : undefined}
      />
    </label>
  );
}
