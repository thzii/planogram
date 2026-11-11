import { t } from "../i18n/core";
import {
  Activity,
  Building2,
  ClipboardList,
  History,
  LayoutDashboard,
  Package,
  ScanLine,
  Settings2,
  Users,
} from "lucide-react";
import { operationalRoles, productReadRoles, type UserRole } from "../api/auth";
export const navigation = [
  {
    label: "System console",
    path: "/system",
    icon: Settings2,
    roles: ["SYSTEM_ADMIN"] as readonly UserRole[],
  },
  {
    label: "Overview",
    path: "/overview",
    icon: LayoutDashboard,
    roles: operationalRoles,
  },
  {
    label: "Analyze shelf",
    path: "/analyze",
    icon: ScanLine,
    roles: operationalRoles,
  },
  {
    label: "Planograms",
    path: "/planograms",
    icon: ClipboardList,
    roles: operationalRoles,
  },
  {
    label: "Products",
    path: "/products",
    icon: Package,
    roles: productReadRoles,
  },
  {
    label: "Stores",
    path: "/stores",
    icon: Building2,
    roles: ["ADMIN"] as readonly UserRole[],
  },
  {
    label: "Users & access",
    path: "/admin/users",
    icon: Users,
    roles: ["ADMIN"] as readonly UserRole[],
  },
  {
    label: "Inspection history",
    path: "/history",
    icon: History,
    roles: operationalRoles,
  },
];
export function pageTitle(path: string) {
  if (path.startsWith("/profile")) return t("Profile & security");
  if (path.startsWith("/results")) return t("Inspection results");
  if (path.startsWith("/processing")) return t("Inspection in progress");
  return (
    navigation.find(
      (item) => path === item.path || path.startsWith(`${item.path}/`),
    )?.label || "Workspace"
  );
}
export const BrandIcon = Activity;
