/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        // ── Dark theme (legacy) ──────────────────────
        primary: '#08090B',
        secondary: '#0D0F12',
        surface: '#111317',
        elevated: '#171A1F',
        accent: '#B8FF5A',
        // ── Light theme tokens ───────────────────────
        'lt-bg':      '#F5F6F8',       // page background
        'lt-surface': '#FFFFFF',       // card / panel background
        'lt-elevated':'#F0F2F5',       // slightly raised surface (inputs, inner cards)
        'lt-border':  'rgba(15,17,21,0.08)', // subtle border
        'lt-border-strong': 'rgba(15,17,21,0.15)',
        'lt-text':    '#0F1115',       // primary text
        'lt-muted':   '#5A5F6B',       // secondary/muted text
        'lt-dim':     '#9CA3AF',       // placeholder / tertiary text
      },
      fontFamily: {
        inter: ['Inter', 'sans-serif'],
        space: ['Space Grotesk', 'sans-serif'],
      },
    },
  },
  plugins: [],
}
