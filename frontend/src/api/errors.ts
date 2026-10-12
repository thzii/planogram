import axios from 'axios';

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
    status: typeof status === 'number' && Number.isInteger(status) && status >= 100 && status <= 599
      ? status : undefined,
  });
};

export const apiErrorMessage = (error: unknown, fallback: string): string => {
  if (!axios.isAxiosError(error)) return fallback;
  if (!error.response) return 'The server could not be reached. Check your connection and try again.';
  const status = error.response.status;
  if (status === 401) return 'Your session is invalid or expired. Please sign in again.';
  if (status === 403) return 'Access denied. You do not have permission to perform this action.';
  if (status === 404) return 'The requested resource was not found or is no longer available.';
  if (status === 500) return 'The system encountered an unexpected error. Please try again later.';
  const body = apiErrorBody(error);
  if (body?.message) return body.message;
  if (status === 409) return 'This change conflicts with the current resource state.';
  if (status === 410) return 'This feature is no longer available.';
  return `${fallback} (HTTP ${status})`;
};

export const apiFieldErrors = (error: unknown): Record<string, string> =>
  apiErrorBody(error)?.fieldErrors ?? {};

export const apiErrorCode = (error: unknown): string | undefined =>
  apiErrorBody(error)?.code;

const apiErrorBody = (error: unknown): ApiErrorResponse | null => {
  if (!axios.isAxiosError(error) || !error.response?.data || typeof error.response.data !== 'object') return null;
  const body = error.response.data as Record<string, unknown>;
  const fieldErrors = body.fieldErrors && typeof body.fieldErrors === 'object'
    ? Object.fromEntries(Object.entries(body.fieldErrors as Record<string, unknown>)
      .filter((entry): entry is [string, string] => typeof entry[1] === 'string'))
    : undefined;
  return {
    code: typeof body.code === 'string' ? body.code : undefined,
    message: typeof body.message === 'string' && body.message.trim() ? body.message : undefined,
    timestamp: typeof body.timestamp === 'string' ? body.timestamp : undefined,
    path: typeof body.path === 'string' ? body.path : undefined,
    fieldErrors,
  };
};
