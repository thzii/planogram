import axios from 'axios';

export const logApiError = (operation: string, error: unknown): void => {
  const status = axios.isAxiosError(error) ? error.response?.status : undefined;
  console.error(operation, {
    status: typeof status === 'number' && Number.isInteger(status) && status >= 100 && status <= 599
      ? status : undefined,
  });
};

export const apiErrorMessage = (error: unknown, fallback: string): string => {
  if (!axios.isAxiosError(error)) return fallback;
  if (error.response?.status === 401) return 'Your session is invalid or expired. Please sign in again.';
  if (error.response?.status === 403) return 'You do not have permission to access this data.';
  const body: unknown = error.response?.data;
  if (body && typeof body === 'object') {
    const details = body as Record<string, unknown>;
    if (typeof details.message === 'string' && details.message) return details.message;
    if (typeof details.error === 'string' && details.error) return details.error;
  }
  return error.response ? `${fallback} (HTTP ${error.response.status})` : `${fallback} The server could not be reached.`;
};
