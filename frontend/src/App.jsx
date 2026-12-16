import { lazy } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth } from "./auth/AuthContext";
import ProtectedRoute from "./auth/ProtectedRoute";
import AppLayout from "./components/layout/AppLayout";
import { homePathFor } from "./components/layout/navigation";
import Login from "./pages/Login";
import Register from "./pages/Register";
import NotFound from "./pages/NotFound";

// Pages load on demand, so the sign-in screen does not download the charts library.
const AdminDashboard = lazy(() => import("./pages/AdminDashboard"));
const TransactionDashboard = lazy(() => import("./pages/TransactionDashboard"));
const Transactions = lazy(() => import("./pages/Transactions"));
const TransactionDetails = lazy(() => import("./pages/TransactionDetails"));
const Alerts = lazy(() => import("./pages/Alerts"));
const Investigation = lazy(() => import("./pages/Investigation"));
const RiskAnalytics = lazy(() => import("./pages/RiskAnalytics"));
const UserManagement = lazy(() => import("./pages/UserManagement"));
const Notifications = lazy(() => import("./pages/Notifications"));
const Profile = lazy(() => import("./pages/Profile"));

const STAFF = ["ADMIN", "FRAUD_ANALYST"];

function HomeRedirect() {
  const { user } = useAuth();
  return <Navigate to={homePathFor(user)} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route index element={<HomeRedirect />} />
          <Route path="dashboard" element={<TransactionDashboard />} />
          <Route path="transactions" element={<Transactions />} />
          <Route path="transactions/:id" element={<TransactionDetails />} />
          <Route path="notifications" element={<Notifications />} />
          <Route path="profile" element={<Profile />} />

          <Route element={<ProtectedRoute roles={STAFF} />}>
            <Route path="admin" element={<AdminDashboard />} />
            <Route path="alerts" element={<Alerts />} />
            <Route path="investigations/:transactionId" element={<Investigation />} />
            <Route path="analytics" element={<RiskAnalytics />} />
          </Route>
          <Route element={<ProtectedRoute roles={["ADMIN"]} />}>
            <Route path="users" element={<UserManagement />} />
          </Route>
          <Route path="*" element={<NotFound />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  );
}
