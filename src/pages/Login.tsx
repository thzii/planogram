import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

const Login: React.FC = () => {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  const handleLogin = (e: React.FormEvent) => {
    e.preventDefault();
    // Mock authentication - in real app, this would call an API
    localStorage.setItem('isAuthenticated', 'true');
    navigate('/overview');
  };

  return (
    <div className="min-h-screen bg-[#08090B] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="flex items-center justify-center min-h-screen px-5">
        <div className="max-w-md w-full">
          {/* Header */}
          <div className="text-center mb-12">
            <SectionLabel className="mb-4">Welcome Back</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-white" style={{ letterSpacing: '-0.04em' }}>
              Sign in to PLANORA
            </h1>
            <p className="mt-4 text-white/50 text-base">
              Access your planogram intelligence dashboard
            </p>
          </div>

          {/* Login Form */}
          <form onSubmit={handleLogin} className="space-y-6">
            <div>
              <label className="block text-white/40 text-sm mb-2">Email</label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@company.com"
                required
                className="w-full bg-[#0D0F12] border border-white/[0.06] rounded-xl px-4 py-3 text-white placeholder:text-white/30 focus:outline-none focus:border-[#B8FF5A]/30 transition-colors"
              />
            </div>

            <div>
              <label className="block text-white/40 text-sm mb-2">Password</label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                required
                className="w-full bg-[#0D0F12] border border-white/[0.06] rounded-xl px-4 py-3 text-white placeholder:text-white/30 focus:outline-none focus:border-[#B8FF5A]/30 transition-colors"
              />
            </div>

            <div className="flex items-center justify-between text-sm">
              <label className="flex items-center gap-2 text-white/50 cursor-pointer">
                <input type="checkbox" className="w-4 h-4 rounded border-white/20 bg-[#0D0F12] focus:ring-[#B8FF5A]" />
                Remember me
              </label>
              <Link to="/forgot-password" className="text-[#B8FF5A] hover:text-[#B8FF5A]/80 transition-colors">
                Forgot password?
              </Link>
            </div>

            <button
              type="submit"
              className="w-full bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/30 focus:outline-none"
            >
              Sign In
            </button>
          </form>

          {/* Demo Note */}
          <div className="mt-8 p-4 bg-[#0D0F12] border border-white/[0.06] rounded-xl">
            <p className="text-white/40 text-xs text-center">
              Demo mode: Enter any email and password to continue
            </p>
          </div>

          {/* Sign Up Link */}
          <div className="mt-8 text-center">
            <p className="text-white/50 text-sm">
              Don't have an account?{' '}
              <Link to="/signup" className="text-[#B8FF5A] hover:text-[#B8FF5A]/80 transition-colors">
                Sign up
              </Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Login;
