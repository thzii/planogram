import { useEffect } from "react";
import { t } from "./core";
import { useI18n } from "./useI18n";

type Control = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;
const isControl = (target: EventTarget | null): target is Control =>
  target instanceof HTMLInputElement ||
  target instanceof HTMLSelectElement ||
  target instanceof HTMLTextAreaElement;

export default function LocaleEffects() {
  const { language } = useI18n();
  useEffect(() => {
    document.documentElement.lang = language;
    for (const control of document.querySelectorAll<Control>(
      "input,select,textarea",
    ))
      control.setCustomValidity("");
  }, [language]);
  useEffect(() => {
    const clear = (event: Event) => {
      if (isControl(event.target)) event.target.setCustomValidity("");
    };
    const invalid = (event: Event) => {
      const control = event.target;
      if (!isControl(control)) return;
      control.setCustomValidity("");
      const validity = control.validity;
      let key = "Enter a valid value.";
      if (validity.valueMissing) key = "Please complete this field.";
      else if (
        validity.typeMismatch &&
        control instanceof HTMLInputElement &&
        control.type === "email"
      )
        key = "Enter a valid email address.";
      else if (validity.tooShort) key = "The value is too short.";
      else if (validity.tooLong) key = "The value is too long.";
      else if (validity.rangeUnderflow || validity.rangeOverflow)
        key = "The value is outside the allowed range.";
      else if (validity.patternMismatch)
        key = "The value does not match the required format.";
      if (!validity.valid) control.setCustomValidity(t(key));
    };
    document.addEventListener("invalid", invalid, true);
    document.addEventListener("input", clear, true);
    document.addEventListener("change", clear, true);
    return () => {
      document.removeEventListener("invalid", invalid, true);
      document.removeEventListener("input", clear, true);
      document.removeEventListener("change", clear, true);
    };
  }, []);
  return null;
}
