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
    <div className="min-h-screen bg-black tracking-[-0.02em]" style={{ fontFamily: "'Inter', sans-serif" }}>
      <Navbar />

      {/* ═══════════════════════════════════════ */}
      {/*  HERO SECTION                           */}
      {/* ═══════════════════════════════════════ */}
      <section
        className="relative w-full overflow-hidden h-screen bg-black select-none"
        style={{ height: '100dvh' }}
      >
        {/* Layer 1 — Base image (z-10) */}
        <div
          className="absolute inset-0 bg-center bg-cover bg-no-repeat z-10 hero-zoom pointer-events-none"
          style={{ backgroundImage: `url(${BG_IMAGE_1})` }}
        />

        {/* Layer 2 — Reveal layer (z-30) */}
        <RevealLayer
          image={BG_IMAGE_2}
          cursorX={cursorPos.x}
          cursorY={cursorPos.y}
          spotlightR={SPOTLIGHT_R}
        />

        {/* Layer 3 — Heading with localized ambient video behind (z-50) */}
        <div className="absolute top-[13%] sm:top-[15%] md:top-[16%] left-0 right-0 flex flex-col items-center text-center px-5 pointer-events-none z-50">
          <div className="relative flex flex-col items-center justify-center p-4 sm:p-6 max-w-6xl w-full">
            {/* Ambient video shifted up to align with 'Layers hold' and enlarged */}
            <div
              className="absolute -top-16 sm:-top-28 md:-top-36 left-1/2 -translate-x-1/2 translate-y-24 w-[56.9vw] max-w-[800px] h-[225px] sm:h-[267px] md:h-[356px] overflow-hidden pointer-events-none z-0 rounded-3xl opacity-95"
              style={{
                maskImage: 'radial-gradient(ellipse 72% 65% at 50% 45%, rgba(0,0,0,1) 35%, rgba(0,0,0,0) 85%)',
                WebkitMaskImage: 'radial-gradient(ellipse 72% 65% at 50% 45%, rgba(0,0,0,1) 35%, rgba(0,0,0,0) 85%)',
              }}
            >
              <video
                autoPlay
                loop
                muted
                playsInline
                className="w-full h-full object-cover scale-110"
              >
                <source src={heroVideo} type="video/mp4" />
              </video>
            </div>

            <h1 className="relative z-10 text-white leading-[0.92]">
              <span
                className="block font-playfair italic font-normal text-7xl sm:text-8xl md:text-[140px] lg:text-[100px] hero-anim hero-reveal"
                style={{ letterSpacing: '-0.05em', animationDelay: '0.25s' }}
              >
                PLANORA
              </span>
            </h1>
          </div>
        </div>

        {/* Layer 4 — Bottom-left paragraph (z-50) */}
        <div
          className="hidden sm:block absolute bottom-10 sm:bottom-12 md:bottom-14 left-8 sm:left-10 md:left-14 max-w-[280px] z-50 hero-anim hero-fade pointer-events-none"
          style={{ animationDelay: '0.7s' }}
        >
          <p className="text-xs sm:text-[13px] text-white/75 leading-relaxed font-light">
            AI-powered shelf analysis for intelligent Planogram compliance. Detect products, compare layouts, and understand every shelf.
          </p>
        </div>

        {/* Layer 5 — Bottom-right block (z-50) */}
        <div
          className="absolute bottom-8 sm:bottom-12 md:bottom-14 right-6 sm:right-10 md:right-14 max-w-[280px] flex flex-col items-start gap-4 z-50 hero-anim hero-fade"
          style={{ animationDelay: '0.85s' }}
        >
          <p className="text-xs sm:text-[13px] text-white/75 leading-relaxed font-light">
            Upload shelf images, select your Planogram, and let Computer Vision reveal compliance issues in seconds.
          </p>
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
