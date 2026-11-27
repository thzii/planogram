import { createContext, useContext } from "react";
import type { CurrentUser, LoginResponse } from "../api/auth";
import { t } from "../i18n/core";

export interface AuthState {
  status: "loading" | "authenticated" | "unauthenticated" | "error";
  user: CurrentUser | null;
  hasToken: boolean;
}

interface AuthContextValue extends AuthState {
  login: (response: LoginResponse) => Promise<void>;
  logout: () => Promise<void>;
  verifySession: () => Promise<boolean>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export const useAuth = (): AuthContextValue => {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error(t("AuthProvider is required."));
  return auth;
};
