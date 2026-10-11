import { BrowserRouter, Routes, Route } from 'react-router-dom';
import Home from './pages/Home';
import Login from './pages/Login';
import Signup from './pages/Signup';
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
import Research from './pages/Research';
import AuthProvider from './auth/AuthProvider';
import ProtectedRoute from './components/ProtectedRoute';
import { productReadRoles } from './api/auth';

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/login" element={<Login />} />
          <Route path="/signup" element={<Signup />} />
          <Route element={<ProtectedRoute />}>
            <Route path="/overview" element={<Overview />} />
            <Route path="/analyze" element={<Analyze />} />
            <Route path="/processing" element={<Processing />} />
            <Route path="/results/:id" element={<Results />} />
            <Route path="/planograms" element={<Planograms />} />
            <Route element={<ProtectedRoute roles={['ADMIN']} />}>
              <Route path="/planograms/create" element={<CreatePlanogram />} />
              <Route path="/planograms/:id/edit" element={<CreatePlanogram />} />
            </Route>
            <Route path="/planograms/:id" element={<PlanogramDetail />} />
            <Route element={<ProtectedRoute roles={productReadRoles} />}>
              <Route path="/products" element={<Products />} />
            </Route>
            <Route element={<ProtectedRoute roles={['ADMIN']} />}>
              <Route path="/products/new" element={<RegisterProduct />} />
              <Route path="/products/:id/setup" element={<RegisterProduct />} />
            </Route>
            <Route path="/history" element={<History />} />
          </Route>
          <Route path="/research" element={<Research />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
