import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';
import { useAuth } from '../auth/authContext';

export default function RoleWorkspace({ kind }: { kind: 'system' | 'trial' }) {
  const { user } = useAuth();
  const system = kind === 'system';
  return <div className="min-h-screen bg-lt-bg"><Navbar /><main className="mx-auto max-w-5xl px-5 pb-16 pt-32">
    <SectionLabel>{system ? 'System administration' : 'Trial workspace'}</SectionLabel>
    <h1 className="mt-4 font-space text-4xl font-semibold text-lt-text">
      {system ? 'Platform controls are isolated from tenant data.' : 'Your trial account is ready.'}
    </h1>
    <p className="mt-4 max-w-2xl text-lt-muted">Signed in as {user?.username} ({user?.role}).</p>
    <div className="lt-card mt-10 p-7">
      <h2 className="text-xl font-semibold text-lt-text">{system ? 'System console' : 'Limited access'}</h2>
      <p className="mt-3 text-sm leading-6 text-lt-muted">
        {system
          ? 'This account can manage global catalog APIs, but it cannot impersonate an organization or read tenant operations. Organization management needs an approved data model before mutation controls can be exposed here.'
          : 'Runtime resources remain disabled until a trial quota and demo-organization policy are configured by the product owner.'}
      </p>
    </div>
  </main></div>;
}
