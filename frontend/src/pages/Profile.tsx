import { useEffect, useMemo, useState } from 'react';
import { Building2, KeyRound, Mail, MapPin, Phone, ShieldCheck, UserRound } from 'lucide-react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { changePassword, operationalRoles, updateCurrentProfile } from '../api/auth';
import { fetchStores, type StoreResponse } from '../api/stores';
import { apiErrorMessage } from '../api/errors';
import { useAuth } from '../auth/authContext';

const roleCopy = {
  SYSTEM_ADMIN: 'Platform administrator for global resources. Tenant data remains isolated.',
  ADMIN: 'Organization administrator with access to users, stores, products and operations.',
  SALES_MANAGER: 'Manages planograms and operations for assigned stores.',
  FIELD_AGENT: 'Runs inspections and reviews data for assigned stores.',
  TRIAL_USER: 'Trial identity with runtime access disabled until a trial policy is configured.',
} as const;

export default function Profile() {
  const { user, verifySession, logout } = useAuth();
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [profile, setProfile] = useState({ fullName: user?.fullName ?? '', email: user?.email ?? '', phone: user?.phone ?? '' });
  const [password, setPassword] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [saving, setSaving] = useState<'profile' | 'password' | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const initials = useMemo(() => (user?.fullName || user?.username || 'U').split(/\s+/).slice(0, 2).map(value => value[0]).join('').toUpperCase(), [user]);

  useEffect(() => {
    if (!user || !operationalRoles.includes(user.role)) return;
    const controller = new AbortController();
    fetchStores(controller.signal).then(setStores).catch(() => undefined);
    return () => controller.abort();
  }, [user]);

  if (!user) return null;

  const saveProfile = async (event: React.FormEvent) => {
    event.preventDefault(); setSaving('profile'); setError(null); setMessage(null);
    try { await updateCurrentProfile(profile); await verifySession(); setMessage('Profile updated successfully.'); }
    catch (err) { setError(apiErrorMessage(err, 'Could not update your profile.')); }
    finally { setSaving(null); }
  };
  const savePassword = async (event: React.FormEvent) => {
    event.preventDefault(); setError(null); setMessage(null);
    if (password.newPassword !== password.confirmPassword) return setError('New password and confirmation do not match.');
    setSaving('password');
    try {
      await changePassword({ currentPassword: password.currentPassword, newPassword: password.newPassword });
      setPassword({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setMessage('Password changed. All sessions were revoked; please sign in again.');
      window.setTimeout(() => { void logout(); }, 900);
    } catch (err) { setError(apiErrorMessage(err, 'Could not change your password.')); setSaving(null); }
  };

  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto max-w-6xl px-5 pb-16 pt-32">
    <SectionLabel>Account settings</SectionLabel><h1 className="mt-3 font-space text-4xl font-semibold text-lt-text">Profile & security</h1>
    <p className="mt-3 text-lt-muted">Review your identity, access scope and sign-in security.</p>
    {message && <p role="status" className="mt-6 rounded-xl border border-green-200 bg-green-50 p-4 text-sm text-green-700">{message}</p>}
    {error && <p role="alert" className="mt-6 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">{error}</p>}
    <div className="mt-8 grid gap-6 lg:grid-cols-[.8fr_1.2fr]">
      <div className="space-y-6"><section className="lt-card p-6"><div className="flex items-center gap-4"><span className="grid h-16 w-16 place-items-center rounded-2xl bg-[#0F1115] text-xl font-semibold text-white">{initials}</span><div><h2 className="text-xl font-semibold text-lt-text">{user.fullName}</h2><p className="text-sm text-lt-muted">@{user.username}</p></div></div>
        <div className="mt-6 space-y-4 text-sm"><Info icon={<ShieldCheck />} label="Role" value={user.role.replaceAll('_', ' ')} /><Info icon={<Building2 />} label="Organization" value={user.orgId ?? 'Platform-level account'} /><Info icon={<Mail />} label="Email" value={user.email} /><Info icon={<Phone />} label="Phone" value={user.phone || 'Not provided'} /></div>
        <div className="mt-6 rounded-xl bg-lt-elevated p-4 text-xs leading-5 text-lt-muted">{roleCopy[user.role]}</div>
      </section>
      <section className="lt-card p-6"><div className="flex items-center gap-2"><MapPin className="h-4 w-4 text-[#e8702a]" /><h2 className="font-semibold text-lt-text">Store access</h2></div>{user.role === 'ADMIN' ? <p className="mt-3 text-sm text-lt-muted">Organization-wide access to all stores.</p> : stores.length ? <div className="mt-4 space-y-2">{stores.map(store => <div key={store.storeId} className="rounded-xl border border-lt-border p-3"><p className="text-sm font-medium text-lt-text">{store.storeName || store.storeCode}</p><p className="mt-1 text-xs text-lt-muted">{store.region || store.address || store.storeId}</p></div>)}</div> : <p className="mt-3 text-sm text-lt-muted">No operational store access is assigned to this account.</p>}</section></div>
      <div className="space-y-6"><form onSubmit={saveProfile} className="lt-card p-6"><div className="flex items-center gap-2"><UserRound className="h-4 w-4 text-[#e8702a]" /><h2 className="text-lg font-semibold text-lt-text">Personal information</h2></div><p className="mt-2 text-sm text-lt-muted">Username, role and organization are managed by an administrator.</p><div className="mt-6 grid gap-4 sm:grid-cols-2"><Field label="Full name" value={profile.fullName} onChange={fullName => setProfile({...profile, fullName})} /><Field label="Email" type="email" value={profile.email} onChange={email => setProfile({...profile, email})} /><Field label="Phone" required={false} value={profile.phone} onChange={phone => setProfile({...profile, phone})} /><Field label="Username" value={user.username} disabled onChange={() => undefined} /></div><button disabled={saving !== null} className="mt-6 rounded-full bg-[#0F1115] px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50">{saving === 'profile' ? 'Saving...' : 'Save profile'}</button></form>
      <form onSubmit={savePassword} className="lt-card p-6"><div className="flex items-center gap-2"><KeyRound className="h-4 w-4 text-[#e8702a]" /><h2 className="text-lg font-semibold text-lt-text">Change password</h2></div><p className="mt-2 text-sm text-lt-muted">Changing your password signs out every active device.</p><div className="mt-6 space-y-4"><Field label="Current password" type="password" value={password.currentPassword} onChange={currentPassword => setPassword({...password, currentPassword})} /><Field label="New password" type="password" minLength={8} value={password.newPassword} onChange={newPassword => setPassword({...password, newPassword})} /><Field label="Confirm new password" type="password" minLength={8} value={password.confirmPassword} onChange={confirmPassword => setPassword({...password, confirmPassword})} /></div><button disabled={saving !== null} className="mt-6 rounded-full bg-[#e8702a] px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50">{saving === 'password' ? 'Updating...' : 'Update password'}</button></form></div>
    </div>
  </main></div>;
}

function Info({ icon, label, value }: { icon: React.ReactNode; label: string; value: string }) { return <div className="flex gap-3 text-lt-muted"><span className="mt-0.5 [&>svg]:h-4 [&>svg]:w-4">{icon}</span><div><p className="text-xs text-lt-dim">{label}</p><p className="mt-0.5 break-all font-medium text-lt-text">{value}</p></div></div>; }
function Field({ label, value, onChange, type = 'text', required = true, disabled = false, minLength }: { label: string; value: string; onChange: (value: string) => void; type?: string; required?: boolean; disabled?: boolean; minLength?: number }) { return <label className="text-sm text-lt-muted">{label}<input type={type} required={required} disabled={disabled} minLength={minLength} value={value} onChange={event => onChange(event.target.value)} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3 text-lt-text disabled:bg-lt-elevated disabled:text-lt-dim" /></label>; }
