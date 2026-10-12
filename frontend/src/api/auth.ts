import axiosClient from './axiosClient';
import type { AuthRequestConfig } from './axiosClient';

export type UserRole = 'SYSTEM_ADMIN' | 'ADMIN' | 'FIELD_AGENT' | 'SALES_MANAGER' | 'TRIAL_USER';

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
}

export const productReadRoles: readonly UserRole[] = ['ADMIN', 'FIELD_AGENT', 'SALES_MANAGER'];
export const operationalRoles: readonly UserRole[] = ['ADMIN', 'FIELD_AGENT', 'SALES_MANAGER'];

export const hasValidOrganizationIdentity = (role: UserRole, orgId: unknown): orgId is string | null =>
  role === 'SYSTEM_ADMIN'
    ? orgId === null
    : typeof orgId === 'string' && Boolean(orgId.trim());

export const fetchCurrentUser = async (signal?: AbortSignal, recoverUnauthorized = true): Promise<CurrentUser> => {
  const config: AuthRequestConfig = { signal, skipAuthRefresh: !recoverUnauthorized };
  const { data } = await axiosClient.get<CurrentUser>('/auth/me', config);
  const roles: readonly string[] = ['SYSTEM_ADMIN', 'ADMIN', 'FIELD_AGENT', 'SALES_MANAGER', 'TRIAL_USER'];
  if (!data || typeof data !== 'object' ||
      typeof data.userId !== 'string' || !data.userId.trim() ||
      typeof data.username !== 'string' || !data.username.trim() ||
      !roles.includes(data.role) ||
      !hasValidOrganizationIdentity(data.role, data.orgId) ||
      (data.isActive !== null && typeof data.isActive !== 'boolean')) {
    throw new Error('The server did not return a valid user identity.');
  }
  return { userId: data.userId, username: data.username, role: data.role,
    orgId: data.orgId, isActive: data.isActive };
};
