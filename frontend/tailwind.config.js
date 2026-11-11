/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,ts,jsx,tsx}"],
  theme: {
    extend: {
      colors: {
        brand: {
          DEFAULT: "rgb(var(--brand-rgb) / <alpha-value>)",
          hover: "rgb(var(--brand-hover-rgb) / <alpha-value>)",
          soft: "rgb(var(--brand-soft-rgb) / <alpha-value>)",
        },
        // ── Dark theme (legacy) ──────────────────────
        primary: "#08090B",
        secondary: "#0D0F12",
        surface: "#111317",
        elevated: "#171A1F",
        accent: "#B8FF5A",
        // ── Light theme tokens ───────────────────────
        "lt-bg": "rgb(var(--page-rgb) / <alpha-value>)", // page background
        "lt-surface": "rgb(var(--surface-rgb) / <alpha-value>)", // card / panel background
        "lt-elevated": "rgb(var(--elevated-rgb) / <alpha-value>)", // slightly raised surface (inputs, inner cards)
        "lt-border": "rgb(var(--border-rgb) / <alpha-value>)", // subtle border
        "lt-border-strong": "rgb(var(--border-strong-rgb) / <alpha-value>)",
        "lt-text": "rgb(var(--text-rgb) / <alpha-value>)", // primary text
        "lt-muted": "rgb(var(--muted-rgb) / <alpha-value>)", // secondary/muted text
        "lt-dim": "rgb(var(--muted-rgb) / <alpha-value>)", // placeholder / tertiary text
      },
      fontFamily: {
        inter: ["Manrope Variable", "sans-serif"],
        space: ["Manrope Variable", "sans-serif"],
      },
    },
  },
  plugins: [],
};
