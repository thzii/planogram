import { useSyncExternalStore } from "react";
import {
  getLanguage,
  getLocale,
  setLanguage,
  subscribeLanguage,
  t,
} from "./core";

export function useI18n() {
  const language = useSyncExternalStore(subscribeLanguage, getLanguage);
  return { language, locale: getLocale(), setLanguage, t };
}
