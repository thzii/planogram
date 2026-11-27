import { Check } from "lucide-react";
import { useId, type InputHTMLAttributes, type ReactNode } from "react";

type Props = Omit<
  InputHTMLAttributes<HTMLInputElement>,
  "type" | "onChange"
> & {
  label: ReactNode;
  description?: ReactNode;
  onChange: (checked: boolean) => void;
};

export default function Checkbox({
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
      className={`ui-choice ui-checkbox ${className}`}
      data-checked={Boolean(props.checked)}
      data-disabled={Boolean(props.disabled)}
      htmlFor={inputId}
    >
      <span className="ui-checkbox-control">
        <input
          {...props}
          id={inputId}
          type="checkbox"
          onChange={(event) => onChange(event.target.checked)}
          aria-labelledby={`${inputId}-label`}
          aria-describedby={description ? `${inputId}-description` : undefined}
        />
        <Check aria-hidden="true" strokeWidth={3} />
      </span>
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
    </label>
  );
}
