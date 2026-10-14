import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import axiosClient from '../api/axiosClient';
import { apiErrorMessage, logApiError } from '../api/errors';
import { homePathForRole, type LoginResponse } from '../api/auth';
import { useAuth } from '../auth/authContext';

const Login: React.FC = () => {
  const navigate = useNavigate();
  const { login } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const res = await axiosClient.post<LoginResponse>('/auth/login', {
        username: username,
        password: password
      });
      await login(res.data);
      navigate(homePathForRole(res.data.role), { replace: true });
    } catch (err) {
      setError(apiErrorMessage(err, 'Login failed. Please check your credentials.'));
      logApiError('Login request failed', err);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="flex items-center justify-center min-h-screen px-5">
        <div className="max-w-md w-full">
          {/* Header */}
          <div className="text-center mb-12">
            <SectionLabel className="mb-4">Welcome Back</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Sign in to PLANORA
            </h1>
            <p className="mt-4 text-lt-muted text-base">
              Access your planogram intelligence dashboard
            </p>
          </div>

          {/* Login Form */}
          <form onSubmit={handleLogin} className="space-y-6">
            {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
            <div>
              <label className="block text-lt-muted text-sm mb-2 font-medium">Username</label>
              <input
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="your username"
                required
                className="w-full bg-lt-surface border border-lt-border rounded-xl px-4 py-3 text-lt-text placeholder:text-lt-dim focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10 transition-all"
              />
            </div>

            <div>
              <label className="block text-lt-muted text-sm mb-2 font-medium">Password</label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                required
                className="w-full bg-lt-surface border border-lt-border rounded-xl px-4 py-3 text-lt-text placeholder:text-lt-dim focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10 transition-all"
              />
            </div>

            <div className="flex items-center justify-between text-sm">
              <label className="flex items-center gap-2 text-lt-muted cursor-pointer">
                <input type="checkbox" className="w-4 h-4 rounded border-lt-border bg-lt-surface accent-[#e8702a]" />
                Remember me
              </label>
              <Link to="/forgot-password" className="font-medium text-[#e8702a] hover:text-[#d2611f]">Forgot password?</Link>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/25 focus:outline-none"
            >
              {submitting ? 'Signing In...' : 'Sign In'}
            </button>
          </form>

          {/* Demo Note */}
          <div className="mt-8 p-4 bg-lt-elevated border border-lt-border rounded-xl">
            <p className="text-lt-muted text-xs text-center">
              Sign in using an existing backend account.
            </p>
          </div>

          {/* Account provisioning note */}
          <div className="mt-8 text-center">
            <p className="text-lt-muted text-sm">Need a workspace? <Link to="/signup" className="font-medium text-[#e8702a] hover:text-[#d2611f]">Register your organization</Link></p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Login;
