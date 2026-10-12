import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import SectionLabel from '../components/SectionLabel';

export default function NotFound() {
  return <div className="min-h-screen bg-lt-bg">
    <Navbar />
    <main className="mx-auto flex min-h-screen max-w-xl flex-col items-center justify-center px-5 text-center">
      <SectionLabel className="mb-4">404</SectionLabel>
      <h1 className="font-space text-4xl font-semibold text-lt-text">Page not found.</h1>
      <p className="mt-4 text-lt-muted">The address may be incorrect or the page may no longer exist.</p>
      <Link to="/" className="mt-7 rounded-full bg-[#e8702a] px-6 py-3 text-sm font-medium text-white">Return Home</Link>
    </main>
  </div>;
}
