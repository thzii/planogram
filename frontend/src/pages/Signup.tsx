import { useState } from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import { apiErrorMessage } from '../api/errors';
import { submitOrganizationRegistration, type RegistrationRequest } from '../api/organizations';

const initial: RegistrationRequest = { orgName: '', contactName: '', contactEmail: '', contactPhone: '', requestedPlan: 'TRIAL' };

export default function Signup() {
  const [form, setForm] = useState(initial); const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null); const [done, setDone] = useState(false);
  const submit = async (event: React.FormEvent) => { event.preventDefault(); setBusy(true); setError(null);
    try { await submitOrganizationRegistration(form); setDone(true); } catch (e) { setError(apiErrorMessage(e, 'Could not submit your registration.')); } finally { setBusy(false); }
  };
  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto max-w-3xl px-5 pb-16 pt-32">
    <p className="text-xs font-semibold uppercase tracking-[.2em] text-[#e8702a]">Organization onboarding</p>
    <h1 className="mt-4 font-space text-4xl font-semibold text-lt-text">Start with PLANORA</h1>
    <p className="mt-3 text-lt-muted">Send your organization details for review. Once approved, the first administrator receives a secure password setup email.</p>
    {done ? <section className="lt-card mt-8 p-8"><h2 className="text-2xl font-semibold text-lt-text">Request received</h2><p className="mt-3 text-lt-muted">We will review your request. Please watch the contact email for the activation link.</p><Link className="mt-6 inline-block rounded-full bg-[#0F1115] px-5 py-2.5 text-sm text-white" to="/login">Back to sign in</Link></section>
    : <form onSubmit={submit} className="lt-card mt-8 grid gap-5 p-7 sm:grid-cols-2">
      <Field label="Organization name" value={form.orgName} onChange={orgName=>setForm({...form,orgName})}/><Field label="Contact name" value={form.contactName} onChange={contactName=>setForm({...form,contactName})}/>
      <Field label="Work email" type="email" value={form.contactEmail} onChange={contactEmail=>setForm({...form,contactEmail})}/><Field label="Phone" required={false} value={form.contactPhone} onChange={contactPhone=>setForm({...form,contactPhone})}/>
      <label className="text-sm text-lt-muted sm:col-span-2">Requested plan<select value={form.requestedPlan} onChange={e=>setForm({...form,requestedPlan:e.target.value as RegistrationRequest['requestedPlan']})} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3 text-lt-text"><option value="TRIAL">Trial</option><option value="PREMIUM">Premium</option></select></label>
      {error&&<p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700 sm:col-span-2">{error}</p>}
      <button disabled={busy} className="rounded-full bg-[#e8702a] px-5 py-3 text-sm font-medium text-white disabled:opacity-50 sm:col-span-2">{busy?'Submitting...':'Submit for review'}</button>
    </form>}
  </main></div>;
}
function Field({label,value,onChange,type='text',required=true}:{label:string;value:string;onChange:(v:string)=>void;type?:string;required?:boolean}) { return <label className="text-sm text-lt-muted">{label}<input required={required} type={type} value={value} onChange={e=>onChange(e.target.value)} className="mt-2 w-full rounded-xl border border-lt-border bg-white px-3 py-3 text-lt-text"/></label>; }
