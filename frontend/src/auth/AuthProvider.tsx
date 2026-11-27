import { isAxiosError } from "axios";
import type { ReactNode } from "react";
import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import type { CurrentUser, LoginResponse } from "../api/auth";
import { fetchCurrentUser } from "../api/auth";
import axiosClient, {
  invalidateClientSession,
  registerSessionHandlers,
} from "../api/axiosClient";
import { logApiError } from "../api/errors";
import { t } from "../i18n/core";
import { useI18n } from "../i18n/useI18n";
import type { AuthState } from "./authContext";
import { AuthContext } from "./authContext";

const clearAnalysis = () => {
  localStorage.removeItem("analysisData");
  for (let index = sessionStorage.length - 1; index >= 0; index--) {
    const key = sessionStorage.key(index);
    if (key?.startsWith("analysisSession:")) sessionStorage.removeItem(key);
  }
};

export default function AuthProvider({ children }: { children: ReactNode }) {
  useI18n();
  const navigate = useNavigate();
  const navigateRef = useRef(navigate);
  useEffect(() => {
    navigateRef.current = navigate;
  }, [navigate]);
  const [state, setState] = useState<AuthState>({
    status: "loading",
    user: null,
    hasToken: false,
  });
  const generation = useRef(0);
  const request = useRef<AbortController | null>(null);
  const expectedToken = useRef<string | null>(null);
  const verifiedUser = useRef<CurrentUser | null>(null);

  const cancelVerification = useCallback(() => {
    generation.current++;
    request.current?.abort();
  }, []);

  const clearSession = useCallback(() => {
    invalidateClientSession();
    cancelVerification();
    expectedToken.current = null;
    verifiedUser.current = null;
    localStorage.removeItem("token");
    localStorage.removeItem("isAuthenticated");
    clearAnalysis();
    setState({ status: "unauthenticated", user: null, hasToken: false });
  }, [cancelVerification]);

  const verifySession = useCallback(
    async (recoverUnauthorized = true): Promise<boolean> => {
      cancelVerification();
      const version = generation.current;
      const token = localStorage.getItem("token");
      expectedToken.current = token;
      verifiedUser.current = null;
      if (!token) {
        clearSession();
        return false;
      }
      const controller = new AbortController();
      request.current = controller;
      setState({ status: "loading", user: null, hasToken: true });
      // A completed request cannot resurrect a logged-out or replaced session.
      const isCurrent = () =>
        !controller.signal.aborted &&
        version === generation.current &&
        localStorage.getItem("token") === expectedToken.current;
      try {
        const user = await fetchCurrentUser(
          controller.signal,
          recoverUnauthorized,
        );
        if (!isCurrent()) return false;
        if (user.isActive === false) {
          clearSession();
          return false;
        }
        verifiedUser.current = user;
        setState({ status: "authenticated", user, hasToken: true });
        return true;
      } catch (error) {
        if (!isCurrent()) return false;
        logApiError("Session verification failed", error);
        if (
          isAxiosError(error) &&
          [401, 403].includes(error.response?.status ?? 0)
        ) {
          clearSession();
        } else {
          // Network/server failures block access without destroying a possibly valid token.
          setState({ status: "error", user: null, hasToken: true });
        }
        return false;
      }
    },
    [clearSession, cancelVerification],
  );

  const login = useCallback(
    async (response: LoginResponse) => {
      if (
        typeof response.accessToken !== "string" ||
        !response.accessToken.trim()
      ) {
        throw new Error(t("Missing access token"));
      }
      clearAnalysis();
      invalidateClientSession();
      localStorage.removeItem("isAuthenticated");
      localStorage.setItem("token", response.accessToken);
      // /me supplies username, role and orgId as well as the current active status.
      if (!(await verifySession(false)))
        throw new Error(t("Session verification failed"));
    },
    [verifySession],
  );

  const logout = useCallback(async () => {
    // Invalidate local state immediately even if the server request stalls or fails.
    let pending: ReturnType<typeof axiosClient.post>;
    try {
      pending = axiosClient.post("/auth/logout");
    } finally {
      clearSession();
    }
    await pending;
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    const unregister = registerSessionHandlers({
      expired: () => {
        clearSession();
        navigateRef.current("/login", { replace: true });
      },
      refreshed: (previousToken, response) => {
        if (expectedToken.current === previousToken)
          expectedToken.current = response.accessToken;
        const user = verifiedUser.current;
        // Ordinary renewal preserves verified identity and in-progress analysis.
        // Only an actual server identity change needs another authoritative /me.
        if (
          user &&
          (user.username !== response.username ||
            user.role !== response.role ||
            user.orgId !== response.orgId)
        ) {
          void verifySession(false);
        }
      },
    });
    localStorage.removeItem("isAuthenticated");
    // Skip the discarded StrictMode effect setup before starting the request.
    queueMicrotask(() => {
      if (active) void verifySession();
    });
    const onStorage = (event: StorageEvent) => {
      if (
        event.storageArea !== localStorage ||
        (event.key !== "token" && event.key !== null)
      )
        return;
      const previousUser = verifiedUser.current;
      invalidateClientSession();
      void verifySession().then((valid) => {
        const currentUser = verifiedUser.current;
        if (
          valid &&
          previousUser &&
          currentUser &&
          (previousUser.userId !== currentUser.userId ||
            previousUser.orgId !== currentUser.orgId)
        )
          clearAnalysis();
      });
    };
    window.addEventListener("storage", onStorage);
    return () => {
      window.removeEventListener("storage", onStorage);
      unregister();
      active = false;
      cancelVerification();
    };
  }, [verifySession, cancelVerification, clearSession]);

  return (
    <AuthContext.Provider value={{ ...state, login, logout, verifySession }}>
      {children}
    </AuthContext.Provider>
  );
}
