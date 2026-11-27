import { ImageOff } from "lucide-react";
import { useCallback, useState } from "react";
import MediaImage from "../../../components/MediaImage";
import { useI18n } from "../../../i18n/useI18n";

export default function ProductImage({
  src,
  alt,
  className = "",
}: {
  src?: string | null;
  alt: string;
  className?: string;
}) {
  const { t } = useI18n();
  const [failedSource, setFailedSource] = useState<string | null>(null);
  const [loadedSource, setLoadedSource] = useState<string | null>(null);
  const unavailable = !src || failedSource === src;
  const loading = !unavailable && loadedSource !== src;
  const markUnavailable = useCallback(
    () => setFailedSource(src ?? null),
    [src],
  );

  return (
    <div className={`product-image ${className}`} data-loading={loading}>
      {unavailable ? (
        <div className="product-image-placeholder" role="img" aria-label={alt}>
          <ImageOff aria-hidden="true" />
          <span>{t(src ? "Image unavailable" : "No image")}</span>
        </div>
      ) : (
        <MediaImage
          key={src}
          src={src}
          alt={alt}
          loading="lazy"
          decoding="async"
          onUnavailable={markUnavailable}
          onError={markUnavailable}
          onLoad={() => setLoadedSource(src)}
        />
      )}
    </div>
  );
}
