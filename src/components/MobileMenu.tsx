import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { X } from 'lucide-react';

interface MobileMenuProps {
  isOpen: boolean;
  onClose: () => void;
  isAuthenticated: boolean;
  onLogout: () => void;
}

const navItems = [
  { label: 'Overview', path: '/overview' },
  { label: 'Analyze', path: '/analyze' },
  { label: 'Planograms', path: '/planograms' },
  { label: 'Products', path: '/products' },
  { label: 'History', path: '/history' },
];

const MobileMenu: React.FC<MobileMenuProps> = ({ isOpen, onClose, isAuthenticated, onLogout }) => {
  const location = useLocation();

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[200] md:hidden">
      {/* Backdrop */}
      <div className="absolute inset-0 bg-black/80 backdrop-blur-xl" onClick={onClose} />

      {/* Menu */}
      <div className="relative z-10 flex flex-col h-full p-6">
        <div className="flex items-center justify-between mb-12">
          <span className="text-white text-xl font-playfair italic">Planogram</span>
          <button
            onClick={onClose}
            className="text-white/70 hover:text-white p-1 transition-colors"
            aria-label="Close menu"
          >
            <X className="w-6 h-6" />
          </button>
        </div>

        {isAuthenticated && (
          <nav className="flex flex-col gap-2">
            {navItems.map((item) => (
              <Link
                key={item.path}
                to={item.path}
                onClick={onClose}
                className={`text-left text-2xl font-medium py-3 px-4 rounded-xl transition-all ${
                  location.pathname === item.path
                    ? 'text-white bg-white/10'
                    : 'text-white/70 hover:text-white hover:bg-white/5'
                }`}
              >
                {item.label}
              </Link>
            ))}
          </nav>
        )}

        <div className="mt-auto pb-8 space-y-3">
          {isAuthenticated ? (
            <button
              onClick={() => {
                onLogout();
                onClose();
              }}
              className="w-full bg-white/10 text-white text-sm font-medium px-7 py-3 rounded-full transition-all hover:bg-white/20 border border-white/20"
            >
              Sign Out
            </button>
          ) : (
            <Link
              to="/login"
              onClick={onClose}
              className="w-full block text-center bg-[#e8702a] text-white text-sm font-medium px-7 py-3 rounded-full transition-all hover:bg-[#d2611f]"
            >
              Sign In
            </Link>
          )}
          <Link
            to="/research"
            onClick={onClose}
            className="w-full block text-center bg-white/10 text-white text-sm font-medium px-7 py-3 rounded-full transition-all hover:bg-white/20 border border-white/20"
          >
            Research
          </Link>
        </div>
      </div>
    </div>
  );
};

export default MobileMenu;
