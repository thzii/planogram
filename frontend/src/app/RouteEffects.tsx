import { useEffect, useLayoutEffect } from "react";
import { useLocation } from "react-router-dom";
import { pageTitle } from "../config/navigation";
const publicTitles: Record<string, string> = {
  "/": "Every shelf. A bigger picture.",
  "/research": "Field notes",
  "/login": "Welcome back",
  "/signup": "Start your workspace",
  "/forgot-password": "Account recovery",
  "/reset-password": "A fresh start",
};
export default function RouteEffects() {
  const { pathname, hash } = useLocation();
  useLayoutEffect(() => {
    if (hash)
      document
        .getElementById(hash.slice(1))
        ?.scrollIntoView({ behavior: "instant" });
    else window.scrollTo({ top: 0, behavior: "instant" });
  }, [pathname, hash]);
  useEffect(() => {
    document.title = `${publicTitles[pathname] || pageTitle(pathname)} — RetailVision`;
  }, [pathname]);
  return null;
}
