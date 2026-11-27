import { t } from "../i18n/core";
import type { AuthRequestConfig } from "./axiosClient";
import axiosClient from "./axiosClient";

export type UserRole =
  | "SYSTEM_ADMIN"
  | "ADMIN"
  | "FIELD_AGENT"
  | "SALES_MANAGER";

export interface LoginResponse {
  accessToken: string;
  username: string;
  role: UserRole;
  orgId: string | null;
}

// The identity fields needed from the backend's UserResponse DTO.
export interface CurrentUser {
  userId: string;
  username: string;
  role: UserRole;
  orgId: string | null;
  isActive: boolean | null;
  fullName: string;
  email: string;
  phone: string | null;
  lastLoginAt: string | null;
}

export const productReadRoles: readonly UserRole[] = [
  "ADMIN",
  "FIELD_AGENT",
  "SALES_MANAGER",
];
export const operationalRoles: readonly UserRole[] = [
  "ADMIN",
  "FIELD_AGENT",
  "SALES_MANAGER",
];
export const planogramEditorRoles: readonly UserRole[] = [
  "ADMIN",
  "SALES_MANAGER",
];

export const homePathForRole = (role: UserRole): string => {
  if (role === "SYSTEM_ADMIN") return "/system";
  if (role === "FIELD_AGENT") return "/analyze";
  return "/overview";
};

export const hasValidOrganizationIdentity = (
  role: UserRole,
  orgId: unknown,
): orgId is string | null =>
  role === "SYSTEM_ADMIN"
    ? orgId === null
    : typeof orgId === "string" && Boolean(orgId.trim());

export const fetchCurrentUser = async (
  signal?: AbortSignal,
  recoverUnauthorized = true,
): Promise<CurrentUser> => {
  const config: AuthRequestConfig = {
    signal,
    skipAuthRefresh: !recoverUnauthorized,
  };
  const { data } = await axiosClient.get<CurrentUser>("/auth/me", config);
  const roles: readonly string[] = [
    "SYSTEM_ADMIN",
    "ADMIN",
    "FIELD_AGENT",
    "SALES_MANAGER",
  ];
  if (
    !data ||
    typeof data !== "object" ||
    typeof data.userId !== "string" ||
    !data.userId.trim() ||
    typeof data.username !== "string" ||
    !data.username.trim() ||
    !roles.includes(data.role) ||
    !hasValidOrganizationIdentity(data.role, data.orgId) ||
    (data.isActive !== null && typeof data.isActive !== "boolean") ||
    typeof data.fullName !== "string" ||
    (data.email !== null && typeof data.email !== "string")
  ) {
    throw new Error(t("The server did not return a valid user identity."));
  }
  return {
    userId: data.userId,
    username: data.username,
    role: data.role,
    orgId: data.orgId,
    isActive: data.isActive,
    fullName: data.fullName,
    phone: data.phone ?? null,
    email: data.email ?? "",
    lastLoginAt: data.lastLoginAt ?? null,
  };
};

export const updateCurrentProfile = async (request: {
  fullName: string;
  email: string;
  phone: string;
}) => (await axiosClient.put<CurrentUser>("/auth/profile", request)).data;

export const changePassword = async (request: {
  currentPassword: string;
  newPassword: string;
}) => {
  await axiosClient.post("/auth/change-password", request);
};
