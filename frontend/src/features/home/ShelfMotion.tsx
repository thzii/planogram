import { t } from "../../i18n/core";
import { useI18n } from "../../i18n/useI18n";
import { useEffect, useRef, useState } from "react";
import shelfVideo from "../../assets/1.mp4";

// The clean master has the same eight-second shelf-building animation without
// the baked checkerboard. Render it directly; no animated white-point filter.
export default function ShelfMotion({
  compact = false,
  floating = false,
}: {
  compact?: boolean;
  floating?: boolean;
}) {
  useI18n();
  const video = useRef<HTMLVideoElement>(null);
  const [unavailable, setUnavailable] = useState(false);
  const [reducedMotion, setReducedMotion] = useState(
    () => window.matchMedia("(prefers-reduced-motion: reduce)").matches,
  );

  useEffect(() => {
    const media = window.matchMedia("(prefers-reduced-motion: reduce)");
    const apply = () => setReducedMotion(media.matches);
    apply();
    media.addEventListener("change", apply);
    return () => media.removeEventListener("change", apply);
  }, []);

  useEffect(() => {
    const media = video.current;
    if (!media) return;
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) void media.play().catch(() => {});
        else media.pause();
      },
      { threshold: 0.15 },
    );
    observer.observe(media);
    return () => observer.disconnect();
  }, [reducedMotion, unavailable]);

  return (
    <div
      className={`shelf-motion ${compact ? "shelf-motion--compact" : ""} ${floating ? "shelf-motion--floating" : ""}`}
    >
      <div className="shelf-motion-media">
        {!reducedMotion && !unavailable ? (
          <video
            ref={video}
            autoPlay
            loop
            muted
            playsInline
            controls={false}
            disablePictureInPicture
            disableRemotePlayback
            preload="metadata"
            poster="/images/shelf-motion-poster.jpg"
            aria-label={t("Animated retail shelf")}
            onError={() => setUnavailable(true)}
          >
            <source
              src={shelfVideo}
              type="video/mp4"
              onError={() => setUnavailable(true)}
            />
          </video>
        ) : (
          <img
            src="/images/shelf-motion-poster.jpg"
            alt={t("Retail shelf with products")}
          />
        )}
      </div>
    </div>
  );
}
