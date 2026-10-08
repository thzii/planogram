import React, { useRef, useEffect } from 'react';

interface RevealLayerProps {
  image: string;
  spotlightR?: number;
  bgPosition?: string;
}

const RevealLayer: React.FC<RevealLayerProps> = ({
  image,
  spotlightR = 260,
  bgPosition = 'center',
}) => {
  const layerRef = useRef<HTMLDivElement>(null);

  // Animate only the mask, without rendering React or encoding a canvas image.
  useEffect(() => {
    const layer = layerRef.current;
    if (!layer) return;
    const mouse = { x: -999, y: -999 };
    const smooth = { x: -999, y: -999 };
    let frame: number | null = null;

    const loop = () => {
      const settled = Math.abs(mouse.x - smooth.x) < 0.1 && Math.abs(mouse.y - smooth.y) < 0.1;
      smooth.x = settled ? mouse.x : smooth.x + (mouse.x - smooth.x) * 0.12;
      smooth.y = settled ? mouse.y : smooth.y + (mouse.y - smooth.y) * 0.12;
      const mask = smooth.x < -100 || smooth.y < -100 ? 'none' :
        `radial-gradient(circle ${spotlightR}px at ${smooth.x}px ${smooth.y}px, rgba(255,255,255,1) 0%, rgba(255,255,255,1) 40%, rgba(255,255,255,0.75) 60%, rgba(255,255,255,0.4) 75%, rgba(255,255,255,0.12) 88%, rgba(255,255,255,0) 100%)`;
      layer.style.maskImage = mask;
      layer.style.webkitMaskImage = mask;
      frame = settled ? null : requestAnimationFrame(loop);
    };

    const handleMouseMove = (event: MouseEvent) => {
      mouse.x = event.clientX;
      mouse.y = event.clientY;
      if (frame === null) frame = requestAnimationFrame(loop);
    };
    window.addEventListener('mousemove', handleMouseMove);
    return () => {
      window.removeEventListener('mousemove', handleMouseMove);
      if (frame !== null) cancelAnimationFrame(frame);
    };
  }, [spotlightR]);

  return (
    <>
      <div
        ref={layerRef}
        className="absolute inset-0 bg-contain bg-no-repeat z-30 pointer-events-none"
        style={{
          backgroundImage: `url(${image})`,
          backgroundPosition: bgPosition,
        }}
      />
    </>
  );
};

export default RevealLayer;
