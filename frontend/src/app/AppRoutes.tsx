import { lazy, Suspense } from "react";
import { LoaderCircle } from "lucide-react";
import { useI18n } from "../i18n/useI18n";
import AppLayout from "../layouts/AppLayout";
import { Routes, Route } from "react-router-dom";
import ProtectedRoute from "../components/ProtectedRoute";
import {
  operationalRoles,
  planogramEditorRoles,
  productReadRoles,
} from "../api/auth";

const Home = lazy(() => import("../pages/Home"));
const Login = lazy(() => import("../pages/Login"));
const Overview = lazy(() => import("../pages/Overview"));
const Analyze = lazy(() => import("../pages/Analyze"));
const Processing = lazy(() => import("../pages/Processing"));
const Results = lazy(() => import("../pages/Results"));
const Planograms = lazy(() => import("../pages/Planograms"));
const PlanogramDetail = lazy(() => import("../pages/PlanogramDetail"));
const CreatePlanogram = lazy(() => import("../pages/CreatePlanogram"));
const Products = lazy(() => import("../pages/Products"));
const RegisterProduct = lazy(() => import("../pages/RegisterProduct"));
const History = lazy(() => import("../pages/History"));
const Stores = lazy(() => import("../pages/Stores"));
const Research = lazy(() => import("../pages/Research"));
const NotFound = lazy(() => import("../pages/NotFound"));
const Users = lazy(() => import("../pages/Users"));
const Profile = lazy(() => import("../pages/Profile"));
const ForgotPassword = lazy(() => import("../pages/ForgotPassword"));
const ResetPassword = lazy(() => import("../pages/ResetPassword"));
const Signup = lazy(() => import("../pages/Signup"));
const SystemConsole = lazy(() => import("../pages/SystemConsole"));

function RouteLoading() {
  const { t } = useI18n();
  return (
    <div className="session-gate" role="status" aria-live="polite">
      <LoaderCircle aria-hidden="true" className="animate-spin" />
      <p>{t("Loading content...")}</p>
    </div>
  );
}

export default function AppRoutes() {
  return (
    <Suspense fallback={<RouteLoading />}>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/signup" element={<Signup />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/reset-password" element={<ResetPassword />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/profile" element={<Profile />} />
            <Route element={<ProtectedRoute roles={operationalRoles} />}>
              <Route path="/overview" element={<Overview />} />
            </Route>
            <Route element={<ProtectedRoute roles={["SYSTEM_ADMIN"]} />}>
              <Route path="/system" element={<SystemConsole />} />
            </Route>
            <Route element={<ProtectedRoute roles={operationalRoles} />}>
              <Route path="/analyze" element={<Analyze />} />
              <Route path="/processing" element={<Processing />} />
              <Route path="/processing/:id" element={<Processing />} />
              <Route path="/results/:id" element={<Results />} />
              <Route path="/planograms" element={<Planograms />} />
              <Route path="/planograms/:id" element={<PlanogramDetail />} />
              <Route path="/history" element={<History />} />
            </Route>
            <Route element={<ProtectedRoute roles={planogramEditorRoles} />}>
              <Route path="/planograms/create" element={<CreatePlanogram />} />
              <Route
                path="/planograms/:id/edit"
                element={<CreatePlanogram />}
              />
            </Route>
            <Route element={<ProtectedRoute roles={productReadRoles} />}>
              <Route path="/products" element={<Products />} />
            </Route>
            <Route element={<ProtectedRoute roles={["ADMIN"]} />}>
              <Route path="/stores" element={<Stores />} />
              <Route path="/admin/users" element={<Users />} />
              <Route path="/products/new" element={<RegisterProduct />} />
              <Route path="/products/:id/setup" element={<RegisterProduct />} />
            </Route>
          </Route>
        </Route>
        <Route path="/research" element={<Research />} />
        <Route path="*" element={<NotFound />} />
      </Routes>
    </Suspense>
  );
}
