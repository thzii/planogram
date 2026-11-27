import { useState } from "react";
import { Link } from "react-router-dom";
import { branding } from "../../config/branding";
import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
export function BrandMark({ className = "" }: { className?: string }) {
  const [failedSource, setFailedSource] = useState<string | null>(null);
  if (branding.logoSrc && failedSource !== branding.logoSrc) {
    return (
      <img
        className={`brand-mark ${className}`}
        src={branding.logoSrc}
        alt=""
        aria-hidden="true"
        onError={() => setFailedSource(branding.logoSrc)}
      />
    );
  }
  return (
    <svg
      className={`brand-mark ${className}`}
      viewBox="0 0 32 32"
      fill="none"
      aria-hidden="true"
    >
      <path
        d="M4 4h6v9H4zm9 0h6v9h-6zm9 0h6v9h-6zM4 18h6v9H4zm9 0h6v9h-6zm9 0h6v9h-6z"
        fill="currentColor"
      />
      <path d="M2 15h28M2 29h28" stroke="currentColor" strokeWidth="1.5" />
    </svg>
  );
}
export default function Brand({
  to = "/",
  onClick,
}: {
  to?: string;
  onClick?: () => void;
}) {
  useI18n();
  return (
    <Link
      to={to}
      onClick={onClick}
      className={`brand-wordmark ${branding.logoSrc && branding.logoIncludesName ? "brand-wordmark--image" : ""}`}
      aria-label={t("RetailVision home")}
    >
      <BrandMark />
      {!(branding.logoSrc && branding.logoIncludesName) && (
        <span>
          {t("RetailVision")}
          <span className="brand-period">.</span>
        </span>
      )}
    </Link>
  );
}
