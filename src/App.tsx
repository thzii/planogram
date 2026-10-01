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
import Products from './pages/Products';
import History from './pages/History';
import Research from './pages/Research';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/signup" element={<Signup />} />
        <Route path="/overview" element={<Overview />} />
        <Route path="/analyze" element={<Analyze />} />
        <Route path="/processing" element={<Processing />} />
        <Route path="/results/:id" element={<Results />} />
        <Route path="/planograms" element={<Planograms />} />
        <Route path="/planograms/:id" element={<PlanogramDetail />} />
        <Route path="/products" element={<Products />} />
        <Route path="/history" element={<History />} />
        <Route path="/research" element={<Research />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
