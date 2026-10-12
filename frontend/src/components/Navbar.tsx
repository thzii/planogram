import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Menu, LogOut } from 'lucide-react';
import MobileMenu from './MobileMenu';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';
import { operationalRoles, productReadRoles } from '../api/auth';
import type { UserRole } from '../api/auth';

const navItems: readonly { label: string; path: string; roles?: readonly UserRole[] }[] = [
  { label: 'Overview', path: '/overview' },
  { label: 'Analyze', path: '/analyze', roles: operationalRoles },
  { label: 'Planograms', path: '/planograms', roles: operationalRoles },
  { label: 'Products', path: '/products', roles: productReadRoles },
  { label: 'Stores', path: '/stores', roles: ['ADMIN'] },
  { label: 'History', path: '/history', roles: operationalRoles },
];

const Navbar: React.FC = () => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const { status, user, logout } = useAuth();
  const isAuthenticated = status === 'authenticated' && user !== null;
  const visibleItems = navItems.filter(item => !item.roles ||
    (user && item.roles.includes(user.role)));
  const location = useLocation();
  const navigate = useNavigate();
  // Light theme across all pages — home has a hero image so inherits the same look
  const isLight = true;

  const handleLogout = async () => {
    const pending = logout();
    navigate('/login', { replace: true });
    try {
      await pending;
    } catch (error) {
      alert(apiErrorMessage(error, 'The server could not confirm sign-out.'));
    }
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
            fill={isLight ? "#0F1115" : "#ffffff"}
            xmlns="http://www.w3.org/2000/svg"
          >
            <path d="M 256 256 L 128 256 L 0 128 L 128 128 Z M 256 128 L 128 128 L 0 0 L 128 0 Z" />
          </svg>
          <span className={`text-xl sm:text-2xl font-playfair italic font-medium tracking-tight ${isLight ? 'text-[#0F1115]' : 'text-white'}`}>Planogram</span>
        </Link>

        {/* CENTER — Desktop Navigation Pill */}
        {isAuthenticated && (
          <div className={`hidden md:flex absolute left-1/2 -translate-x-1/2 backdrop-blur-md rounded-full px-2 py-1.5 items-center gap-0.5 ${isLight ? 'bg-[#0F1115]/[0.04] border border-[#0F1115]/10 shadow-sm' : 'bg-white/[0.12] border border-white/20'}`}>
            {visibleItems.map((item) => {
              const isActive = location.pathname === item.path;
              return (
                <Link
                  key={item.path}
                  to={item.path}
                  className={`px-3.5 py-1.5 rounded-full text-xs sm:text-sm font-medium transition-colors ${
                    isActive
                      ? (isLight ? 'text-[#0F1115] font-semibold' : 'text-white font-semibold')
                      : (isLight ? 'text-gray-500 hover:bg-[#0F1115]/5 hover:text-[#0F1115]' : 'text-white/70 hover:bg-white/10 hover:text-white')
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
            className={`hidden md:flex items-center gap-2 text-xs sm:text-sm font-medium px-5 sm:px-6 py-2 sm:py-2.5 rounded-full transition-all active:scale-95 border ${isLight ? 'bg-[#0F1115]/5 text-[#0F1115] border-[#0F1115]/10 hover:bg-[#0F1115]/10' : 'bg-white/10 text-white border-white/20 hover:bg-white/20'}`}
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
          className={`md:hidden p-1 transition-colors ${isLight ? 'text-gray-600 hover:text-[#0F1115]' : 'text-white/80 hover:text-white'}`}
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
        navItems={visibleItems}
        onLogout={handleLogout}
        isLight={isLight}
      />
    </>
  );
};

export default Navbar;
