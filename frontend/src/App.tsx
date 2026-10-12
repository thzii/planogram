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
import Unavailable from './pages/Unavailable';
import NotFound from './pages/NotFound';
import AuthProvider from './auth/AuthProvider';
import ProtectedRoute from './components/ProtectedRoute';
import { operationalRoles, productReadRoles } from './api/auth';

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/login" element={<Login />} />
          <Route path="/signup" element={<Unavailable feature="Public registration" />} />
          <Route path="/forgot-password" element={<Unavailable feature="Password recovery" />} />
          <Route element={<ProtectedRoute />}>
            <Route path="/overview" element={<Overview />} />
            <Route element={<ProtectedRoute roles={operationalRoles} />}>
              <Route path="/analyze" element={<Analyze />} />
              <Route path="/processing" element={<Processing />} />
              <Route path="/processing/:id" element={<Processing />} />
              <Route path="/results/:id" element={<Results />} />
              <Route path="/planograms" element={<Planograms />} />
              <Route path="/planograms/create" element={<CreatePlanogram />} />
              <Route path="/planograms/:id/edit" element={<CreatePlanogram />} />
              <Route path="/planograms/:id" element={<PlanogramDetail />} />
              <Route path="/history" element={<History />} />
            </Route>
            <Route element={<ProtectedRoute roles={productReadRoles} />}>
              <Route path="/products" element={<Products />} />
            </Route>
            <Route element={<ProtectedRoute roles={['ADMIN']} />}>
              <Route path="/stores" element={<Stores />} />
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
