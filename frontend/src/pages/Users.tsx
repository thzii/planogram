import { useEffect, useMemo, useState } from 'react';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { apiErrorMessage } from '../api/errors';
import { fetchStores, type StoreResponse } from '../api/stores';
import { assignUserStore, createUser, fetchUsers, fetchUserStores, removeUserStore, setUserStatus, type CreateUserRequest, type UserResponse } from '../api/users';

const emptyForm: CreateUserRequest = { username: '', password: '', fullName: '', email: '', phone: '', role: 'FIELD_AGENT', isActive: true };
const assignable = new Set(['FIELD_AGENT', 'SALES_MANAGER']);

export default function Users() {
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [stores, setStores] = useState<StoreResponse[]>([]);
  const [selected, setSelected] = useState<UserResponse | null>(null);
  const [assigned, setAssigned] = useState<StoreResponse[]>([]);
  const [form, setForm] = useState<CreateUserRequest>(emptyForm);
  const [creating, setCreating] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([fetchUsers(controller.signal), fetchStores(controller.signal)])
      .then(([nextUsers, nextStores]) => { setUsers(nextUsers); setStores(nextStores); })
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load organization users.')); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!selected || !assignable.has(selected.role)) { setAssigned([]); return; }
    const controller = new AbortController();
    fetchUserStores(selected.userId, controller.signal).then(setAssigned)
      .catch(err => { if (!controller.signal.aborted) setError(apiErrorMessage(err, 'Failed to load store assignments.')); });
    return () => controller.abort();
  }, [selected]);

  const assignedIds = useMemo(() => new Set(assigned.map(store => store.storeId)), [assigned]);
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy(true); setError(null);
    try { const created = await createUser(form); setUsers(current => [...current, created]); setForm(emptyForm); setCreating(false); }
    catch (err) { setError(apiErrorMessage(err, 'Failed to create user.')); }
    finally { setBusy(false); }
  };
  const toggleStatus = async (user: UserResponse) => {
    setBusy(true); setError(null);
    try { const updated = await setUserStatus(user.userId, !user.isActive); setUsers(current => current.map(item => item.userId === updated.userId ? updated : item)); setSelected(updated); }
    catch (err) { setError(apiErrorMessage(err, 'Failed to update user status.')); }
    finally { setBusy(false); }
  };
  const toggleStore = async (store: StoreResponse) => {
    if (!selected) return; setBusy(true); setError(null);
    try {
      if (assignedIds.has(store.storeId)) { await removeUserStore(selected.userId, store.storeId); setAssigned(current => current.filter(item => item.storeId !== store.storeId)); }
      else { const added = await assignUserStore(selected.userId, store.storeId); setAssigned(current => [...current, added]); }
    } catch (err) { setError(apiErrorMessage(err, 'Failed to update store assignment.')); }
    finally { setBusy(false); }
  };

  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto max-w-7xl px-5 pb-16 pt-32">
    <div className="flex flex-wrap items-end justify-between gap-4"><div><SectionLabel>Organization administration</SectionLabel><h1 className="mt-3 font-space text-4xl font-semibold text-lt-text">Users and store access</h1></div><button onClick={() => setCreating(value => !value)} className="rounded-full bg-[#e8702a] px-5 py-2.5 text-sm font-medium text-white">{creating ? 'Cancel' : 'Add user'}</button></div>
    {error && <p role="alert" className="mt-6 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">{error}</p>}
    {creating && <form onSubmit={submit} className="lt-card mt-6 grid gap-4 p-6 md:grid-cols-2">
      <Input label="Username" value={form.username} onChange={username => setForm({...form, username})} /><Input label="Temporary password" type="password" value={form.password} onChange={password => setForm({...form, password})} />
      <Input label="Full name" value={form.fullName} onChange={fullName => setForm({...form, fullName})} /><Input label="Email" type="email" value={form.email} onChange={email => setForm({...form, email})} />
      <Input label="Phone" required={false} value={form.phone} onChange={phone => setForm({...form, phone})} /><label className="text-sm text-lt-muted">Role<select className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3" value={form.role} onChange={e => setForm({...form, role: e.target.value as CreateUserRequest['role']})}><option value="ADMIN">ADMIN</option><option value="SALES_MANAGER">SALES_MANAGER</option><option value="FIELD_AGENT">FIELD_AGENT</option><option value="TRIAL_USER">TRIAL_USER</option></select></label>
      <button disabled={busy} className="rounded-full bg-[#0F1115] px-5 py-3 text-sm text-white disabled:opacity-50 md:col-span-2">Create user</button>
    </form>}
    <div className="mt-8 grid gap-6 lg:grid-cols-[1.1fr_.9fr]"><section className="space-y-3">{users.map(user => <button key={user.userId} onClick={() => setSelected(user)} className={`lt-card w-full p-5 text-left ${selected?.userId === user.userId ? 'ring-2 ring-[#e8702a]/30' : ''}`}><div className="flex justify-between gap-3"><div><p className="font-medium text-lt-text">{user.fullName}</p><p className="mt-1 text-sm text-lt-muted">{user.username} · {user.email}</p></div><span className="text-xs font-semibold text-lt-muted">{user.role}</span></div><p className={`mt-3 text-xs ${user.isActive ? 'text-green-700' : 'text-amber-700'}`}>{user.isActive ? 'ACTIVE' : 'INACTIVE'}</p></button>)}</section>
      <aside className="lt-card h-fit p-6">{selected ? <><h2 className="text-xl font-semibold text-lt-text">{selected.fullName}</h2><p className="mt-2 text-sm text-lt-muted">{selected.role}</p><button disabled={busy} onClick={() => void toggleStatus(selected)} className="mt-5 rounded-full border border-lt-border px-4 py-2 text-sm">{selected.isActive ? 'Deactivate user' : 'Reactivate user'}</button>{assignable.has(selected.role) ? <div className="mt-7"><h3 className="font-medium text-lt-text">Store assignments</h3><p className="mt-1 text-xs text-lt-muted">Only active assignments grant operational access.</p><div className="mt-4 space-y-2">{stores.map(store => <label key={store.storeId} className="flex items-center gap-3 rounded-xl border border-lt-border p-3 text-sm"><input type="checkbox" disabled={busy || store.isActive === false} checked={assignedIds.has(store.storeId)} onChange={() => void toggleStore(store)} /><span>{store.storeName || store.storeCode}</span></label>)}</div></div> : <p className="mt-7 text-sm text-lt-muted">This role does not use store assignments.</p>}</> : <p className="text-sm text-lt-muted">Select a user to manage status and store access.</p>}</aside></div>
  </main></div>;
}

function Input({ label, value, onChange, type = 'text', required = true }: { label: string; value: string; onChange: (value: string) => void; type?: string; required?: boolean }) {
  return <label className="text-sm text-lt-muted">{label}<input required={required} type={type} value={value} onChange={event => onChange(event.target.value)} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3 text-lt-text" /></label>;
}
