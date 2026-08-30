import React, { useState, useRef, useEffect } from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import RevealLayer from '../components/RevealLayer';
import { BG_IMAGE_1, BG_IMAGE_2 } from '../data/detections';
import heroVideo from '../assets/202608230349.mp4';

/* ────────────────────────────────────────── */
/*  Home Page — PLANORA Hero                  */
/* ────────────────────────────────────────── */

const SPOTLIGHT_R = 220;

const Home: React.FC = () => {
  /* ── Cursor spotlight state ──────────────── */
  const mouse = useRef({ x: -999, y: -999 });
  const smooth = useRef({ x: -999, y: -999 });
  const rafRef = useRef<number | null>(null);
  const [cursorPos, setCursorPos] = useState({ x: -999, y: -999 });

  useEffect(() => {
    const handleMouseMove = (e: MouseEvent) => {
      mouse.current.x = e.clientX;
      mouse.current.y = e.clientY;
    };

    const loop = () => {
      smooth.current.x += (mouse.current.x - smooth.current.x) * 0.12;
      smooth.current.y += (mouse.current.y - smooth.current.y) * 0.12;
      setCursorPos({ x: smooth.current.x, y: smooth.current.y });
      rafRef.current = requestAnimationFrame(loop);
    };

    window.addEventListener('mousemove', handleMouseMove);
    rafRef.current = requestAnimationFrame(loop);

    return () => {
      window.removeEventListener('mousemove', handleMouseMove);
      if (rafRef.current !== null) cancelAnimationFrame(rafRef.current);
    };
  }, []);

  return (
    <div className="min-h-screen bg-[#FAFAFA] tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      {/* ═══════════════════════════════════════ */}
      {/*  HERO SECTION                           */}
      {/* ═══════════════════════════════════════ */}
      <section
        className="relative w-full overflow-hidden h-screen bg-[#FAFAFA] select-none"
        style={{ height: '100dvh' }}
      >
        {/* Layer 1 — Base image (z-10) */}
        <div
          className="absolute inset-0 bg-contain bg-no-repeat z-10 hero-zoom pointer-events-none"
          style={{ backgroundImage: `url(${BG_IMAGE_1})`, backgroundPosition: 'calc(50% + 190px) center' }}
        />

        {/* Layer 2 — Reveal layer (z-30) */}
        <RevealLayer
          image={BG_IMAGE_2}
          cursorX={cursorPos.x}
          cursorY={cursorPos.y}
          spotlightR={SPOTLIGHT_R}
          bgPosition="calc(50% + 190px) center"
        />

        {/* Layer 3 — Top Left Video */}
        <div className="absolute top-20 sm:top-24 -left-4 sm:-left-8 md:-left-12 w-[320px] sm:w-[480px] md:w-[650px] aspect-video z-50 pointer-events-none opacity-90 hero-anim hero-fade mix-blend-multiply" style={{ animationDelay: '0.4s' }}>
          <video
            autoPlay
            loop
            muted
            playsInline
            className="w-full h-full object-cover mix-blend-multiply contrast-125 brightness-110"
          >
            <source src={heroVideo} type="video/mp4" />
          </video>
        </div>

        {/* Layer 4 — Bottom-left paragraph (z-50) */}
        <div
          className="hidden sm:block absolute bottom-10 sm:bottom-12 md:bottom-14 left-8 sm:left-10 md:left-14 max-w-[280px] z-50 hero-anim hero-fade pointer-events-none"
          style={{ animationDelay: '0.7s' }}
        >
          <p className="text-xs sm:text-[13px] text-[#0F1115] leading-relaxed font-semibold">
            AI-powered shelf analysis for intelligent Planogram compliance. Detect products, compare layouts, and understand every shelf.
          </p>
        </div>

        {/* Layer 5 — Bottom-right block (z-50) */}
        <div
          className="absolute bottom-8 sm:bottom-12 md:bottom-14 right-6 sm:right-10 md:right-14 max-w-[280px] flex flex-col items-start gap-4 z-50 hero-anim hero-fade"
          style={{ animationDelay: '0.85s' }}
        >
          <Link
            to="/analyze"
            className="bg-[#e8702a] hover:bg-[#d2611f] text-white text-xs sm:text-sm font-medium px-6 sm:px-7 py-2.5 sm:py-3 rounded-full transition-all hover:scale-[1.03] active:scale-95 hover:shadow-lg hover:shadow-[#e8702a]/30 focus:outline-none cursor-pointer pointer-events-auto"
          >
            Analyze a Shelf
          </Link>
        </div>
      </section>
    </div>
  );
};

export default Home;
