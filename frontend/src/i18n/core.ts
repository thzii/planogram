import vi from "./vi.json";

export type Language = "en" | "vi";
export type MessageValues = Record<string, string | number | null | undefined>;
const STORAGE_KEY = "retailvision.language";
const messages: Record<string, string> = vi;
const reverse = new Map(
  Object.entries(messages).map(([key, value]) => [value, key]),
);
const listeners = new Set<() => void>();
const readLanguage = (): Language => {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    if (saved === "en" || saved === "vi") return saved;
  } catch {
    /* Storage may be unavailable in a private browsing context. */
  }
  return navigator.language.toLowerCase().startsWith("vi") ? "vi" : "en";
};
let language: Language = readLanguage();
export const getLanguage = () => language;
export const getLocale = () => (language === "vi" ? "vi-VN" : "en-US");
export const subscribeLanguage = (listener: () => void) => {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
};
export const setLanguage = (next: Language) => {
  language = next;
  try {
    localStorage.setItem(STORAGE_KEY, next);
  } catch {
    /* Use the in-memory preference. */
  }
  document.documentElement.lang = next;
  for (const listener of listeners) listener();
};
window.addEventListener("storage", (event) => {
  if (event.key !== STORAGE_KEY && event.key !== null) return;
  language = readLanguage();
  document.documentElement.lang = language;
  for (const listener of listeners) listener();
});
document.documentElement.lang = language;

const interpolate = (message: string, values: MessageValues = {}) =>
  message.replace(/\{(\w+)\}/g, (match, key: string) =>
    key in values ? String(values[key] ?? "—") : match,
  );

const escapePattern = (value: string) =>
  value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
const templates = Object.entries(messages)
  .filter(([key]) => key.includes("{"))
  .flatMap(([source, translated]) =>
    [source, translated].map((pattern) => {
      const names: string[] = [];
      let previous = 0;
      let expression = "^";
      for (const match of pattern.matchAll(/\{(\w+)\}/g)) {
        expression +=
          escapePattern(pattern.slice(previous, match.index)) + "([\\s\\S]*?)";
        names.push(match[1]);
        previous = match.index + match[0].length;
      }
      expression += escapePattern(pattern.slice(previous)) + "$";
      return { source, names, expression: new RegExp(expression) };
    }),
  );

/** English source messages are stable keys; interpolated user data stays unchanged. */
export function t(key: string, values?: MessageValues): string {
  let source = reverse.get(key) ?? key;
  if (!values && !(source in messages)) {
    for (const template of templates) {
      const match = template.expression.exec(key);
      if (!match) continue;
      source = template.source;
      values = Object.fromEntries(
        template.names.map((name, index) => [name, match[index + 1]]),
      );
      break;
    }
  }
  const translated =
    language === "vi"
      ? (messages[source] ?? messages[source.toUpperCase()] ?? source)
      : source;
  return interpolate(translated, values);
}

export const messageExists = (key: string) =>
  key in messages || reverse.has(key);
