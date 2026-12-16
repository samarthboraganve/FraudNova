import { Navigate, Outlet, useLocation } from "react-router-dom";
import { ShieldOff } from "lucide-react";
import { useAuth } from "./AuthContext";
import EmptyState from "../components/ui/EmptyState";

/** Requires a signed-in user and, when `roles` is given, at least one of those roles. */
export default function ProtectedRoute({ roles }) {
  const { isAuthenticated, hasRole } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (roles && !hasRole(...roles)) {
    return <EmptyState icon={ShieldOff} title="You do not have access to this page" hint="Ask an administrator if you need a different role." />;
  }
  return <Outlet />;
}
