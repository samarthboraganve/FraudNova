import { Activity, ArrowLeftRight, Bell, ChartColumn, LayoutDashboard, Settings, ShieldAlert, Users } from "lucide-react";

/** access: "all" | "staff" (ADMIN + FRAUD_ANALYST) | "admin" */
export const NAV_ITEMS = [
  { group: "Monitoring", to: "/admin", label: "Admin Dashboard", icon: LayoutDashboard, access: "staff" },
  { group: "Monitoring", to: "/dashboard", label: "Transaction Dashboard", icon: Activity, access: "all" },
  { group: "Monitoring", to: "/transactions", label: "All Transactions", icon: ArrowLeftRight, access: "all" },
  { group: "Fraud", to: "/alerts", label: "Fraud Alerts", icon: ShieldAlert, access: "staff" },
  { group: "Fraud", to: "/analytics", label: "Risk Analytics", icon: ChartColumn, access: "staff" },
  { group: "Administration", to: "/users", label: "User Management", icon: Users, access: "admin" },
  { group: "Account", to: "/notifications", label: "Notification Center", icon: Bell, access: "all" },
  { group: "Account", to: "/profile", label: "Profile & Settings", icon: Settings, access: "all" },
];

export function visibleNav(user) {
  const roles = user?.roles || [];
  const admin = roles.includes("ADMIN");
  const staff = admin || roles.includes("FRAUD_ANALYST");
  return NAV_ITEMS.filter((i) => i.access === "all" || (i.access === "staff" && staff) || (i.access === "admin" && admin));
}

export function homePathFor(user) {
  const roles = user?.roles || [];
  return roles.includes("ADMIN") || roles.includes("FRAUD_ANALYST") ? "/admin" : "/dashboard";
}
