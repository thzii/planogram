import { useEffect, useRef, type CSSProperties } from "react";
/** A local pointer mask: no global listeners, and no React renders per animation frame. */
export default function RevealLayer({
  image,
  spotlightR = 180,
  showAll = false,
}: {
  image: string;
  spotlightR?: number;
  showAll?: boolean;
}) {
  const layer = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const element = layer.current;
    const parent = element?.parentElement;
    if (!element || !parent || showAll) return;
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)");
    let frame: number | null = null;
    let active = false;
    let targetX = 0,
      targetY = 0,
      x = 0,
      y = 0;
    const draw = () => {
      x += (targetX - x) * 0.18;
      y += (targetY - y) * 0.18;
      element.style.setProperty("--reveal-x", `${x}px`);
      element.style.setProperty("--reveal-y", `${y}px`);
      if (
        active &&
        (Math.abs(targetX - x) > 0.2 || Math.abs(targetY - y) > 0.2)
      )
        frame = requestAnimationFrame(draw);
      else frame = null;
    };
    const move = (event: PointerEvent) => {
      if (event.pointerType === "touch") return;
      const rect = parent.getBoundingClientRect();
      // Keep mask coordinates in the image's CSS space under zoom/scaling.
      targetX = (event.clientX - rect.left) * (parent.clientWidth / rect.width);
      targetY =
        (event.clientY - rect.top) * (parent.clientHeight / rect.height);
      if (!active || reduce.matches) {
        x = targetX;
        y = targetY;
      }
      active = true;
      element.dataset.active = "true";
      if (frame === null) frame = requestAnimationFrame(draw);
    };
    const leave = () => {
      active = false;
      element.dataset.active = "false";
      if (frame !== null) cancelAnimationFrame(frame);
      frame = null;
    };
    parent.addEventListener("pointermove", move);
    parent.addEventListener("pointerleave", leave);
    return () => {
      parent.removeEventListener("pointermove", move);
      parent.removeEventListener("pointerleave", leave);
      if (frame !== null) cancelAnimationFrame(frame);
    };
  }, [showAll]);
  return (
    <div
      ref={layer}
      className={`shelf-reveal ${showAll ? "shelf-reveal--all" : ""}`}
      data-testid="shelf-reveal"
      style={
        {
          "--reveal-radius": `${spotlightR}px`,
        } as CSSProperties
      }
      aria-hidden="true"
    >
      <img src={image} alt="" draggable={false} />
    </div>
  );
}
