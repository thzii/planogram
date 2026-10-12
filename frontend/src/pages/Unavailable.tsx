import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

export default function Unavailable({ feature }: { feature: string }) {
  return <div className="min-h-screen bg-lt-bg">
    <Navbar />
    <main className="mx-auto flex min-h-screen max-w-xl flex-col items-center justify-center px-5 text-center">
      <SectionLabel className="mb-4">Unavailable</SectionLabel>
      <h1 className="font-space text-4xl font-semibold text-lt-text">{feature} is not available.</h1>
      <p className="mt-4 text-lt-muted">Account management is intentionally deferred for this demo. Use an account provisioned by an administrator.</p>
      <Link to="/login" className="mt-7 rounded-full bg-[#e8702a] px-6 py-3 text-sm font-medium text-white">Back to Sign In</Link>
    </main>
  </div>;
}
