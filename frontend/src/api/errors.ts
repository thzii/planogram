import { getLanguage, messageExists, t } from "../i18n/core";
import axios from "axios";

export interface ApiErrorResponse {
  code?: string;
  message?: string;
  timestamp?: string;
  path?: string;
  fieldErrors?: Record<string, string>;
}

export const logApiError = (operation: string, error: unknown): void => {
  const status = axios.isAxiosError(error) ? error.response?.status : undefined;
  console.error(operation, {
    status:
      typeof status === "number" &&
      Number.isInteger(status) &&
      status >= 100 &&
      status <= 599
        ? status
        : undefined,
  });
};

const localizedError = (
  message: string | undefined,
  fallback: string,
  serverLanguage?: unknown,
) => {
  if (!message) return t(fallback);
  if (messageExists(message)) return t(message);
  if (
    getLanguage() === "en" ||
    serverLanguage === getLanguage() ||
    /[À-ỹ]/.test(message)
  )
    return message;
  return t(fallback);
};

/** Worker failure details are stored in their original language. */
export const inspectionFailureMessage = (reason?: string | null) =>
  localizedError(
    reason || undefined,
    "The inspection could not be completed. Please try another image or contact support.",
  );

export const apiErrorMessage = (error: unknown, fallback: string): string => {
  if (!axios.isAxiosError(error)) return t(fallback);
  if (!error.response)
    return t(
      "The server could not be reached. Check your connection and try again.",
    );
  const status = error.response.status;
  const body = apiErrorBody(error);
  const language = error.response.headers?.["content-language"];
  if (status === 401) {
    const login = error.config?.url?.split("?")[0].endsWith("/auth/login");
    return login
      ? t("Invalid username or password")
      : t("Your session is invalid or expired. Please sign in again.");
  }
  if (status === 403)
    return t(
      "Access denied. You do not have permission to perform this action.",
    );
  if (status === 404)
    return t("The requested resource was not found or is no longer available.");
  if (status >= 500)
    return t(
      "The system encountered an unexpected error. Please try again later.",
    );
  if (body?.message) return localizedError(body.message, fallback, language);
  if (status === 409)
    return t("This change conflicts with the current resource state.");
  if (status === 410) return t("This feature is no longer available.");
  return t(fallback);
};

export const apiFieldErrors = (error: unknown): Record<string, string> =>
  Object.fromEntries(
    Object.entries(apiErrorBody(error)?.fieldErrors ?? {}).map(
      ([key, value]) => [
        key,
        localizedError(value, "Check the highlighted fields and try again."),
      ],
    ),
  );

export const apiErrorCode = (error: unknown): string | undefined =>
  apiErrorBody(error)?.code;

const apiErrorBody = (error: unknown): ApiErrorResponse | null => {
  if (
    !axios.isAxiosError(error) ||
    !error.response?.data ||
    typeof error.response.data !== "object"
  )
    return null;
  const body = error.response.data as Record<string, unknown>;
  const fieldErrors =
    body.fieldErrors && typeof body.fieldErrors === "object"
      ? Object.fromEntries(
          Object.entries(body.fieldErrors as Record<string, unknown>).filter(
            (entry): entry is [string, string] => typeof entry[1] === "string",
          ),
        )
      : undefined;
  return {
    code: typeof body.code === "string" ? body.code : undefined,
    message:
      typeof body.message === "string" && body.message.trim()
        ? body.message
        : undefined,
    timestamp: typeof body.timestamp === "string" ? body.timestamp : undefined,
    path: typeof body.path === "string" ? body.path : undefined,
    fieldErrors,
  };
};
