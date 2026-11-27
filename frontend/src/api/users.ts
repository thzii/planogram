import type { UserRole } from "./auth";
import axiosClient from "./axiosClient";
import type { StoreResponse } from "./stores";

export interface UserResponse {
  userId: string;
  orgId: string;
  role: UserRole;
  username: string;
  fullName: string;
  email: string;
  phone: string | null;
  isActive: boolean;
}

export interface CreateUserRequest {
  username: string;
  password: string;
  fullName: string;
  email: string;
  phone: string;
  role: Exclude<UserRole, "SYSTEM_ADMIN">;
  isActive: boolean;
}

export const fetchUsers = async (signal?: AbortSignal) =>
  (await axiosClient.get<UserResponse[]>("/users", { signal })).data;

export const createUser = async (request: CreateUserRequest) =>
  (await axiosClient.post<UserResponse>("/users", request)).data;

export const setUserStatus = async (userId: string, isActive: boolean) =>
  (
    await axiosClient.patch<UserResponse>(
      `/users/${encodeURIComponent(userId)}/status`,
      { isActive },
    )
  ).data;

export const fetchUserStores = async (userId: string, signal?: AbortSignal) =>
  (
    await axiosClient.get<StoreResponse[]>(
      `/users/${encodeURIComponent(userId)}/stores`,
      { signal },
    )
  ).data;

export const assignUserStore = async (userId: string, storeId: string) =>
  (
    await axiosClient.post<StoreResponse>(
      `/users/${encodeURIComponent(userId)}/stores/${encodeURIComponent(storeId)}`,
    )
  ).data;

export const removeUserStore = async (userId: string, storeId: string) => {
  await axiosClient.delete(
    `/users/${encodeURIComponent(userId)}/stores/${encodeURIComponent(storeId)}`,
  );
};
