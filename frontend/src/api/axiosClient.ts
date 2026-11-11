import { getLanguage } from "../i18n/core";
import { t } from "../i18n/core";
import axios from "axios";
import type { AxiosRequestConfig, InternalAxiosRequestConfig } from "axios";
import type { LoginResponse } from "./auth";
import { logApiError } from "./errors";

export interface AuthRequestConfig extends AxiosRequestConfig {
  skipAuthRefresh?: boolean;
}

interface RecoveryConfig extends InternalAxiosRequestConfig {
  skipAuthRefresh?: boolean;
  _retry?: boolean;
  _sessionVersion?: number;
}

const excludedAuth = [
  "/auth/login",
  "/auth/refresh",
  "/auth/logout",
  "/auth/forgot-password",
  "/auth/reset-password",
  "/organization-registrations",
];
const isPublicAuth = (url = "") =>
  excludedAuth.includes(url.split("?")[0].replace(/^\/api\//, "/"));
let sessionVersion = 0;
let refreshFlight: {
  promise: Promise<string>;
  controller: AbortController;
} | null = null;
let sessionHandlers: {
  expired: () => void;
  refreshed: (previousToken: string, response: LoginResponse) => void;
} | null = null;

export const registerSessionHandlers = (
  handlers: NonNullable<typeof sessionHandlers>,
) => {
  sessionHandlers = handlers;
  return () => {
    if (sessionHandlers === handlers) sessionHandlers = null;
  };
};

// Called for logout/login/account replacement, never for ordinary token renewal.
export const invalidateClientSession = () => {
  sessionVersion++;
  refreshFlight?.controller.abort();
  refreshFlight = null;
};

const axiosClient = axios.create({
  baseURL: "/api",
});

axiosClient.interceptors.request.use((config) => {
  config.headers.set("Accept-Language", getLanguage());
  const recovery = config as RecoveryConfig;
  if (recovery._retry && recovery._sessionVersion !== sessionVersion) {
    throw new axios.CanceledError(t("The session changed before retry."));
  }
  recovery._sessionVersion ??= sessionVersion;
  const token = localStorage.getItem("token");
  // These endpoints authenticate credentials/cookies, not an access token.
  // An expired Bearer token would be rejected by JwtAuthFilter before login.
  const publicAuth = isPublicAuth(config.url);
  if (token && config.headers && !publicAuth) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

const refreshAccessToken = (
  previousToken: string,
  version: number,
): Promise<string> => {
  if (refreshFlight) return refreshFlight.promise;
  const controller = new AbortController();
  const flight = { controller, promise: Promise.resolve("") };
  flight.promise = axiosClient
    .post<LoginResponse>("/auth/refresh", undefined, {
      signal: controller.signal,
    })
    .then(({ data }) => {
      if (
        controller.signal.aborted ||
        version !== sessionVersion ||
        localStorage.getItem("token") !== previousToken
      ) {
        throw new axios.CanceledError(t("The session changed during refresh."));
      }
      if (
        !data ||
        typeof data.accessToken !== "string" ||
        !data.accessToken.trim() ||
        typeof data.username !== "string" ||
        !data.username.trim() ||
        typeof data.role !== "string" ||
        !data.role.trim() ||
        (data.role === "SYSTEM_ADMIN"
          ? data.orgId !== null
          : typeof data.orgId !== "string" || !data.orgId.trim())
      ) {
        throw new Error(t("Invalid refresh response."));
      }
      localStorage.setItem("token", data.accessToken);
      sessionHandlers?.refreshed(previousToken, data);
      return data.accessToken;
    })
    .catch((refreshError: unknown) => {
      // Clear the session before releasing waiters or the single-flight slot.
      if (
        version === sessionVersion &&
        localStorage.getItem("token") === previousToken
      ) {
        logApiError("Access token refresh failed", refreshError);
        expireSession();
      }
      throw refreshError;
    })
    .finally(() => {
      if (refreshFlight === flight) refreshFlight = null;
    });
  refreshFlight = flight;
  return flight.promise;
};

const expireSession = () => {
  invalidateClientSession();
  localStorage.removeItem("token");
  localStorage.removeItem("isAuthenticated");
  sessionHandlers?.expired();
};

axiosClient.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (
      !axios.isAxiosError(error) ||
      error.response?.status !== 401 ||
      !error.config
    )
      throw error;
    const config = error.config as RecoveryConfig;
    if (
      isPublicAuth(config.url) ||
      config.skipAuthRefresh ||
      config.signal?.aborted
    )
      throw error;
    const token = localStorage.getItem("token");
    const version = config._sessionVersion;
    if (!token || version !== sessionVersion) throw error;
    if (config._retry) {
      if (config.headers.Authorization === `Bearer ${token}`) expireSession();
      throw error;
    }
    config._retry = true;
    try {
      // A late 401 for the old JWT can reuse a renewal that already completed.
      if (config.headers.Authorization === `Bearer ${token}`) {
        await refreshAccessToken(token, version);
      }
    } catch {
      throw error;
    }
    if (version !== sessionVersion || !localStorage.getItem("token"))
      throw error;
    // The existing request interceptor supplies the current Bearer header.
    return axiosClient.request(config);
  },
);

export default axiosClient;
