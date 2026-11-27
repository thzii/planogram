import axios from "axios";
import { apiErrorMessage } from "../../api/errors";
import type { StoreRequest, StoreResponse } from "../../api/stores";
import { t } from "../../i18n/core";

export interface StoreFormState {
  storeCode: string;
  storeName: string;
  address: string;
  region: string;
  gpsLat: string;
  gpsLong: string;
  ownerName: string;
  ownerPhone: string;
  isActive: boolean;
}

export const emptyForm: StoreFormState = {
  storeCode: "",
  storeName: "",
  address: "",
  region: "",
  gpsLat: "",
  gpsLong: "",
  ownerName: "",
  ownerPhone: "",
  isActive: true,
};

export function toForm(store: StoreResponse): StoreFormState {
  return {
    storeCode: store.storeCode ?? "",
    storeName: store.storeName ?? "",
    address: store.address ?? "",
    region: store.region ?? "",
    gpsLat: store.gpsLat?.toString() ?? "",
    gpsLong: store.gpsLong?.toString() ?? "",
    ownerName: store.ownerName ?? "",
    ownerPhone: store.ownerPhone ?? "",
    isActive: store.isActive !== false,
  };
}

export function toRequest(form: StoreFormState): StoreRequest {
  const optional = (value: string) => value.trim() || null;
  return {
    storeCode: optional(form.storeCode),
    storeName: form.storeName.trim(),
    address: optional(form.address),
    region: optional(form.region),
    gpsLat: form.gpsLat.trim() ? Number(form.gpsLat) : null,
    gpsLong: form.gpsLong.trim() ? Number(form.gpsLong) : null,
    ownerName: optional(form.ownerName),
    ownerPhone: optional(form.ownerPhone),
    isActive: form.isActive,
  };
}

export function validate(form: StoreFormState): string | null {
  if (!form.storeName.trim()) return t("Store Name is required.");
  const latitude = form.gpsLat.trim() ? Number(form.gpsLat) : null;
  const longitude = form.gpsLong.trim() ? Number(form.gpsLong) : null;
  if (
    latitude !== null &&
    (!Number.isFinite(latitude) || latitude < -90 || latitude > 90)
  )
    return t("Latitude must be between -90 and 90.");
  if (
    longitude !== null &&
    (!Number.isFinite(longitude) || longitude < -180 || longitude > 180)
  )
    return t("Longitude must be between -180 and 180.");
  if ((latitude === null) !== (longitude === null))
    return t("Provide both latitude and longitude, or leave both empty.");
  return null;
}

export function storeSaveErrorMessage(
  error: unknown,
  operation: "create" | "update",
): string {
  if (axios.isAxiosError(error) && error.response?.status === 409) {
    return t("Store Code already exists in your organization.");
  }
  if (axios.isAxiosError(error) && error.response?.status === 400) {
    return t(
      "Some store fields are invalid. Check the field lengths and GPS coordinates.",
    );
  }
  return apiErrorMessage(
    error,
    t("Failed to {value0} store.", { value0: operation }),
  );
}
