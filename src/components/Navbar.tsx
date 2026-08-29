import React, { useState, useEffect } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Menu, LogOut } from 'lucide-react';
import MobileMenu from './MobileMenu';

const navItems = [
  { label: 'Overview', path: '/overview' },
  { label: 'Analyze', path: '/analyze' },
  { label: 'Planograms', path: '/planograms' },
  { label: 'Products', path: '/products' },
  { label: 'History', path: '/history' },
];

const Navbar: React.FC = () => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    const checkAuth = () => {
      const auth = localStorage.getItem('isAuthenticated');
      setIsAuthenticated(auth === 'true');
    };
    checkAuth();
    window.addEventListener('storage', checkAuth);
    return () => window.removeEventListener('storage', checkAuth);
  }, []);

  const handleLogout = () => {
    localStorage.removeItem('isAuthenticated');
    setIsAuthenticated(false);
    navigate('/');
  };

  return (
    <>
      <nav className="fixed top-0 left-0 right-0 z-[100] flex items-center justify-between px-5 py-4 sm:px-8 sm:py-5">
        {/* LEFT — Logo */}
        <Link to="/" className="flex items-center gap-2.5 cursor-pointer">
          <svg
            width="24"
            height="24"
            viewBox="0 0 256 256"
            fill="#ffffff"
            xmlns="http://www.w3.org/2000/svg"
          >
            <path d="M 256 256 L 128 256 L 0 128 L 128 128 Z M 256 128 L 128 128 L 0 0 L 128 0 Z" />
          </svg>
          <span className="text-white text-xl sm:text-2xl font-playfair italic font-medium tracking-tight">Planogram</span>
        </Link>

        {/* CENTER — Desktop Navigation Pill */}
        {isAuthenticated && (
          <div className="hidden md:flex absolute left-1/2 -translate-x-1/2 bg-white/[0.12] backdrop-blur-md border border-white/20 rounded-full px-2 py-1.5 items-center gap-0.5">
            {navItems.map((item) => {
              const isActive = location.pathname === item.path;
              return (
                <Link
                  key={item.path}
                  to={item.path}
                  className={`px-3.5 py-1.5 rounded-full text-xs sm:text-sm font-medium transition-colors ${
                    isActive
                      ? 'text-white font-semibold'
                      : 'text-white/70 hover:bg-white/10 hover:text-white'
                  }`}
                >
                  {item.label}
                </Link>
              );
            })}
          </div>
        )}

        {/* RIGHT — Desktop Auth Button */}
        {isAuthenticated ? (
          <button
            onClick={handleLogout}
            className="hidden md:flex items-center gap-2 bg-white/10 text-white text-xs sm:text-sm font-medium px-5 sm:px-6 py-2 sm:py-2.5 rounded-full hover:bg-white/20 transition-all active:scale-95 border border-white/20"
          >
            <LogOut className="w-4 h-4" />
            Sign Out
          </button>
        ) : (
          <Link
            to="/login"
            className="hidden md:block bg-[#e8702a] hover:bg-[#d2611f] text-white text-xs sm:text-sm font-medium px-5 sm:px-6 py-2 sm:py-2.5 rounded-full transition-all active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/30"
          >
            Sign In
          </Link>
        )}

        {/* RIGHT — Mobile hamburger */}
        <button
          className="md:hidden text-white/80 hover:text-white p-1 transition-colors"
          onClick={() => setMobileOpen(true)}
          aria-label="Open menu"
        >
          <Menu className="w-6 h-6" />
        </button>
      </nav>

      <MobileMenu 
        isOpen={mobileOpen} 
        onClose={() => setMobileOpen(false)}
        isAuthenticated={isAuthenticated}
        onLogout={handleLogout}
      />
    </>
  );
};

export default Navbar;
