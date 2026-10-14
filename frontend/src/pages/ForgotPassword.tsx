import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Mail } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import axiosClient from '../api/axiosClient';
import { apiErrorMessage } from '../api/errors';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy(true); setError(null);
    try { await axiosClient.post('/auth/forgot-password', { email }); setSent(true); }
    catch (err) { setError(apiErrorMessage(err, 'Password recovery is temporarily unavailable.')); }
    finally { setBusy(false); }
  };
  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto flex min-h-screen max-w-md flex-col justify-center px-5 py-28">
    <div className="lt-card p-7 sm:p-9"><span className="grid h-12 w-12 place-items-center rounded-2xl bg-[#e8702a]/10 text-[#e8702a]"><Mail className="h-5 w-5" /></span><SectionLabel className="mt-6">Account recovery</SectionLabel><h1 className="mt-3 font-space text-3xl font-semibold text-lt-text">Forgot your password?</h1>
    {sent ? <div className="mt-6"><p role="status" className="rounded-xl border border-green-200 bg-green-50 p-4 text-sm leading-6 text-green-800">If an active account matches that email, a password reset link has been sent. Check your inbox and spam folder.</p><Link to="/login" className="mt-6 inline-block text-sm font-medium text-[#e8702a]">Back to sign in</Link></div> : <form onSubmit={submit} className="mt-6"><p className="text-sm leading-6 text-lt-muted">Enter the email address associated with your account. The reset link expires after 15 minutes.</p>{error && <p role="alert" className="mt-4 rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p>}<label className="mt-5 block text-sm text-lt-muted">Email address<input type="email" required autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-4 py-3 text-lt-text outline-none focus:border-[#e8702a]/50" placeholder="you@company.com" /></label><button disabled={busy} className="mt-6 w-full rounded-full bg-[#e8702a] px-6 py-3 text-sm font-medium text-white disabled:opacity-50">{busy ? 'Sending...' : 'Send reset link'}</button><Link to="/login" className="mt-5 block text-center text-sm text-lt-muted hover:text-lt-text">Back to sign in</Link></form>}
    </div></main></div>;
}
