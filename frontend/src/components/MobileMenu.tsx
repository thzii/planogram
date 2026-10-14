import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { X } from 'lucide-react';

interface MobileMenuProps {
  isOpen: boolean;
  onClose: () => void;
  isAuthenticated: boolean;
  navItems: readonly { label: string; path: string }[];
  onLogout: () => void;
  isLight?: boolean;
}

const MobileMenu: React.FC<MobileMenuProps> = ({ isOpen, onClose, isAuthenticated, navItems, onLogout, isLight }) => {
  const location = useLocation();

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[200] md:hidden">
      {/* Backdrop */}
      <div className={`absolute inset-0 backdrop-blur-xl ${isLight ? 'bg-white/90' : 'bg-black/80'}`} onClick={onClose} />

      {/* Menu */}
      <div className="relative z-10 flex flex-col h-full p-6">
        <div className="flex items-center justify-between mb-12">
          <span className={`text-xl font-playfair italic ${isLight ? 'text-[#0F1115]' : 'text-white'}`}>Planogram</span>
          <button
            onClick={onClose}
            className={`p-1 transition-colors ${isLight ? 'text-gray-600 hover:text-[#0F1115]' : 'text-white/70 hover:text-white'}`}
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
                    ? (isLight ? 'text-[#0F1115] bg-[#0F1115]/5' : 'text-white bg-white/10')
                    : (isLight ? 'text-gray-500 hover:text-[#0F1115] hover:bg-[#0F1115]/5' : 'text-white/70 hover:text-white hover:bg-white/5')
                }`}
              >
                {item.label}
              </Link>
            ))}
          </nav>
        )}

        <div className="mt-auto pb-8 space-y-3">
          {isAuthenticated ? (
            <><Link to="/profile" onClick={onClose} className={`w-full block text-center text-sm font-medium px-7 py-3 rounded-full border ${isLight ? 'bg-white text-[#0F1115] border-[#0F1115]/10' : 'bg-white/10 text-white border-white/20'}`}>My profile</Link><button
              onClick={() => {
                onLogout();
                onClose();
              }}
              className={`w-full text-sm font-medium px-7 py-3 rounded-full transition-all border ${isLight ? 'bg-[#0F1115]/5 text-[#0F1115] border-[#0F1115]/10 hover:bg-[#0F1115]/10' : 'bg-white/10 text-white border-white/20 hover:bg-white/20'}`}
            >
              Sign Out
            </button></>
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
            className={`w-full block text-center text-sm font-medium px-7 py-3 rounded-full transition-all border ${isLight ? 'bg-[#0F1115]/5 text-[#0F1115] border-[#0F1115]/10 hover:bg-[#0F1115]/10' : 'bg-white/10 text-white border-white/20 hover:bg-white/20'}`}
          >
            Research
          </Link>
        </div>
      </div>
    </div>
  );
};

export default MobileMenu;
