import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { KeyRound } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import axiosClient from '../api/axiosClient';
import { apiErrorMessage } from '../api/errors';

export default function ResetPassword() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const [form, setForm] = useState({ password: '', confirm: '' });
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(token ? null : 'This password reset link is invalid.');
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setError(null);
    if (form.password !== form.confirm) return setError('Password and confirmation do not match.');
    setBusy(true);
    try { await axiosClient.post('/auth/reset-password', { token, newPassword: form.password }); setDone(true); }
    catch (err) { setError(apiErrorMessage(err, 'This password reset link is invalid or expired.')); }
    finally { setBusy(false); }
  };
  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto flex min-h-screen max-w-md flex-col justify-center px-5 py-28"><div className="lt-card p-7 sm:p-9"><span className="grid h-12 w-12 place-items-center rounded-2xl bg-[#e8702a]/10 text-[#e8702a]"><KeyRound className="h-5 w-5" /></span><SectionLabel className="mt-6">Secure reset</SectionLabel><h1 className="mt-3 font-space text-3xl font-semibold text-lt-text">Set a new password</h1>{done ? <div className="mt-6"><p role="status" className="rounded-xl border border-green-200 bg-green-50 p-4 text-sm text-green-800">Your password was updated and all previous sessions were signed out.</p><Link to="/login" className="mt-6 inline-block rounded-full bg-[#e8702a] px-6 py-3 text-sm font-medium text-white">Sign in</Link></div> : <form onSubmit={submit} className="mt-6 space-y-4">{error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p>}<Password label="New password" value={form.password} onChange={password => setForm({...form, password})} /><Password label="Confirm new password" value={form.confirm} onChange={confirm => setForm({...form, confirm})} /><p className="text-xs text-lt-muted">Use at least 8 characters. The link works once and expires after 15 minutes.</p><button disabled={busy || !token} className="w-full rounded-full bg-[#e8702a] px-6 py-3 text-sm font-medium text-white disabled:opacity-50">{busy ? 'Updating...' : 'Reset password'}</button></form>}</div></main></div>;
}

function Password({ label, value, onChange }: { label: string; value: string; onChange: (value: string) => void }) { return <label className="block text-sm text-lt-muted">{label}<input type="password" required minLength={8} maxLength={100} autoComplete="new-password" value={value} onChange={event => onChange(event.target.value)} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-4 py-3 text-lt-text outline-none focus:border-[#e8702a]/50" /></label>; }
