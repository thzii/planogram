import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

const Signup: React.FC = () => {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  const handleSignup = (e: React.FormEvent) => {
    e.preventDefault();
    // No public registration endpoint exists in the current backend.
    // So we just mock a success message and redirect to login.
    alert('Mock Registration: In a real app, this would register your account. Please login using your existing credentials.');
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-lt-bg tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      <div className="flex items-center justify-center min-h-screen px-5">
        <div className="max-w-md w-full">
          {/* Header */}
          <div className="text-center mb-12">
            <SectionLabel className="mb-4">Create Account</SectionLabel>
            <h1 className="font-space text-3xl sm:text-4xl md:text-5xl font-semibold text-lt-text" style={{ letterSpacing: '-0.04em' }}>
              Join PLANORA
            </h1>
            <p className="mt-4 text-lt-muted text-base">
              Start optimizing your retail execution today
            </p>
          </div>

          {/* Signup Form */}
          <form onSubmit={handleSignup} className="space-y-6">
            <div>
              <label className="block text-lt-muted text-sm mb-2 font-medium">Full Name</label>
              <input
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="John Doe"
                required
                className="w-full bg-lt-surface border border-lt-border rounded-xl px-4 py-3 text-lt-text placeholder:text-lt-dim focus:outline-none focus:border-[#e8702a]/40 focus:ring-2 focus:ring-[#e8702a]/10 transition-all"
              />
            </div>

            <div>
              <label className="block text-lt-muted text-sm mb-2 font-medium">Email</label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@company.com"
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

            <button
              type="submit"
              className="w-full bg-[#e8702a] hover:bg-[#d2611f] text-white text-sm font-medium px-6 py-3 rounded-full transition-all hover:scale-[1.02] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/25 focus:outline-none"
            >
              Sign Up
            </button>
          </form>

          {/* Demo Note */}
          <div className="mt-8 p-4 bg-lt-elevated border border-lt-border rounded-xl">
            <p className="text-lt-muted text-xs text-center">
              Note: Account creation must be done by an Administrator in the backend.
            </p>
          </div>

          {/* Login Link */}
          <div className="mt-8 text-center">
            <p className="text-lt-muted text-sm">
              Already have an account?{' '}
              <Link to="/login" className="text-[#e8702a] hover:text-[#d2611f] transition-colors font-medium">
                Log in
              </Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Signup;
