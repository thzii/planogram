import { useEffect, useState } from "react";
import type { ImgHTMLAttributes } from "react";
import axiosClient from "../api/axiosClient";
import { useAuth } from "../auth/authContext";

type Props = ImgHTMLAttributes<HTMLImageElement> & {
  src: string;
  onUnavailable?: () => void;
};

/** New managed media needs Bearer authentication; existing external images stay unchanged. */
export default function MediaImage({ src, onUnavailable, ...props }: Props) {
  const { user, status } = useAuth();
  const managed = src.startsWith("/api/media/files/");
  const key = `${user?.username ?? ""}:${user?.orgId ?? ""}:${src}`;
  const [loaded, setLoaded] = useState<{ key: string; url: string } | null>(
    null,
  );
  useEffect(() => {
    if (!managed || status !== "authenticated") return;
    const controller = new AbortController();
    let objectUrl: string | undefined;
    void axiosClient
      .get<Blob>(src.slice("/api".length), {
        responseType: "blob",
        signal: controller.signal,
      })
      .then(({ data }) => {
        if (controller.signal.aborted) return;
        objectUrl = URL.createObjectURL(data);
        setLoaded({ key, url: objectUrl });
      })
      .catch(() => {
        if (!controller.signal.aborted) onUnavailable?.();
      });
    return () => {
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [src, managed, status, key, onUnavailable]);
  const imageSrc = managed
    ? status === "authenticated" && loaded?.key === key
      ? loaded.url
      : undefined
    : src;
  return <img {...props} src={imageSrc} />;
}
