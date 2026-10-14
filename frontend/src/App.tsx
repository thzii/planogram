import { BrowserRouter, Routes, Route } from 'react-router-dom';
import Home from './pages/Home';
import Login from './pages/Login';
import Overview from './pages/Overview';
import Analyze from './pages/Analyze';
import Processing from './pages/Processing';
import Results from './pages/Results';
import Planograms from './pages/Planograms';
import PlanogramDetail from './pages/PlanogramDetail';
import CreatePlanogram from './pages/CreatePlanogram';
import Products from './pages/Products';
import RegisterProduct from './pages/RegisterProduct';
import History from './pages/History';
import Stores from './pages/Stores';
import Research from './pages/Research';
import NotFound from './pages/NotFound';
import AuthProvider from './auth/AuthProvider';
import ProtectedRoute from './components/ProtectedRoute';
import { operationalRoles, planogramEditorRoles, productReadRoles } from './api/auth';
import Users from './pages/Users';
import RoleWorkspace from './pages/RoleWorkspace';
import Profile from './pages/Profile';
import ForgotPassword from './pages/ForgotPassword';
import ResetPassword from './pages/ResetPassword';
import Signup from './pages/Signup';
import SystemConsole from './pages/SystemConsole';

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/login" element={<Login />} />
          <Route path="/signup" element={<Signup />} />
          <Route path="/forgot-password" element={<ForgotPassword />} />
          <Route path="/reset-password" element={<ResetPassword />} />
          <Route element={<ProtectedRoute />}>
            <Route path="/profile" element={<Profile />} />
            <Route element={<ProtectedRoute roles={operationalRoles} />}>
              <Route path="/overview" element={<Overview />} />
            </Route>
            <Route element={<ProtectedRoute roles={['SYSTEM_ADMIN']} />}>
              <Route path="/system" element={<SystemConsole />} />
            </Route>
            <Route element={<ProtectedRoute roles={['TRIAL_USER']} />}>
              <Route path="/trial" element={<RoleWorkspace kind="trial" />} />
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
              <Route path="/planograms/:id/edit" element={<CreatePlanogram />} />
            </Route>
            <Route element={<ProtectedRoute roles={productReadRoles} />}>
              <Route path="/products" element={<Products />} />
            </Route>
            <Route element={<ProtectedRoute roles={['ADMIN']} />}>
              <Route path="/stores" element={<Stores />} />
              <Route path="/admin/users" element={<Users />} />
              <Route path="/products/new" element={<RegisterProduct />} />
              <Route path="/products/:id/setup" element={<RegisterProduct />} />
            </Route>
          </Route>
          <Route path="/research" element={<Research />} />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
