export type ReturnLocation = {
  returnTo?: string;
  returnState?: ReturnLocation;
};
const destinations = [
  "/products",
  "/planograms",
  "/history",
  "/overview",
  "/analyze",
  "/stores",
  "/admin/users",
  "/system",
  "/profile",
];
export function safeReturnTo(value: unknown, fallback: string) {
  if (
    typeof value !== "string" ||
    !value.startsWith("/") ||
    value.startsWith("//")
  )
    return fallback;
  try {
    const url = new URL(value, window.location.origin);
    if (
      url.origin !== window.location.origin ||
      (!destinations.includes(url.pathname) &&
        !/^\/planograms\/(?!create$)[^/]+$/.test(url.pathname))
    )
      return fallback;
    return url.pathname + url.search;
  } catch {
    return fallback;
  }
}
