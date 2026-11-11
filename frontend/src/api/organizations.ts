import axiosClient from "./axiosClient";

export type SubscriptionPlan = "TRIAL" | "PREMIUM";
export type OrganizationStatus = "ACTIVE" | "INACTIVE" | "SUSPENDED";
export type RegistrationStatus = "PENDING" | "APPROVED" | "REJECTED";

export interface RegistrationRequest {
  orgName: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  requestedPlan: SubscriptionPlan;
}
export interface RegistrationResponse extends RegistrationRequest {
  registrationId: string;
  status: RegistrationStatus;
  rejectionReason: string | null;
  createdAt: string;
  reviewedAt: string | null;
}
export interface OrganizationResponse {
  orgId: string;
  orgName: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string | null;
  subscriptionPlan: SubscriptionPlan;
  status: OrganizationStatus;
  createdAt: string;
  userCount: number;
}
export interface OrganizationRequest {
  orgName: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  subscriptionPlan: SubscriptionPlan;
}

export const submitOrganizationRegistration = async (
  request: RegistrationRequest,
) =>
  (
    await axiosClient.post<RegistrationResponse>(
      "/organization-registrations",
      request,
    )
  ).data;
export const fetchOrganizations = async (signal?: AbortSignal) =>
  (
    await axiosClient.get<OrganizationResponse[]>("/system/organizations", {
      signal,
    })
  ).data;
export const fetchRegistrations = async (signal?: AbortSignal) =>
  (
    await axiosClient.get<RegistrationResponse[]>(
      "/system/organization-registrations",
      { signal },
    )
  ).data;
export const createOrganization = async (request: OrganizationRequest) =>
  (
    await axiosClient.post<OrganizationResponse>(
      "/system/organizations",
      request,
    )
  ).data;
export const updateOrganization = async (organization: OrganizationResponse) =>
  (
    await axiosClient.put<OrganizationResponse>(
      `/system/organizations/${encodeURIComponent(organization.orgId)}`,
      organization,
    )
  ).data;
export const approveRegistration = async (id: string) =>
  (
    await axiosClient.post<OrganizationResponse>(
      `/system/organization-registrations/${encodeURIComponent(id)}/approve`,
    )
  ).data;
export const rejectRegistration = async (id: string, reason: string) =>
  (
    await axiosClient.post<RegistrationResponse>(
      `/system/organization-registrations/${encodeURIComponent(id)}/reject`,
      { reason },
    )
  ).data;
