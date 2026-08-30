import React, { useRef, useEffect } from 'react';

interface RevealLayerProps {
  image: string;
  cursorX: number;
  cursorY: number;
  spotlightR?: number;
  bgPosition?: string;
}

const RevealLayer: React.FC<RevealLayerProps> = ({
  image,
  cursorX,
  cursorY,
  spotlightR = 260,
  bgPosition = 'center',
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const layerRef = useRef<HTMLDivElement>(null);

  // Resize canvas to match viewport
  useEffect(() => {
    const resize = () => {
      const canvas = canvasRef.current;
      if (!canvas) return;
      canvas.width = window.innerWidth;
      canvas.height = window.innerHeight;
    };
    resize();
    window.addEventListener('resize', resize);
    return () => window.removeEventListener('resize', resize);
  }, []);

  // Update mask on each cursor change
  useEffect(() => {
    const canvas = canvasRef.current;
    const layer = layerRef.current;
    if (!canvas || !layer) return;

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, canvas.width, canvas.height);

    // If cursor is offscreen, hide
    if (cursorX < -100 || cursorY < -100) {
      layer.style.maskImage = 'none';
      layer.style.webkitMaskImage = 'none';
      return;
    }

    const grad = ctx.createRadialGradient(
      cursorX,
      cursorY,
      0,
      cursorX,
      cursorY,
      spotlightR
    );
    grad.addColorStop(0, 'rgba(255,255,255,1)');
    grad.addColorStop(0.4, 'rgba(255,255,255,1)');
    grad.addColorStop(0.6, 'rgba(255,255,255,0.75)');
    grad.addColorStop(0.75, 'rgba(255,255,255,0.4)');
    grad.addColorStop(0.88, 'rgba(255,255,255,0.12)');
    grad.addColorStop(1, 'rgba(255,255,255,0)');

    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(cursorX, cursorY, spotlightR, 0, Math.PI * 2);
    ctx.fill();

    const dataUrl = canvas.toDataURL();
    layer.style.maskImage = `url(${dataUrl})`;
    layer.style.webkitMaskImage = `url(${dataUrl})`;
    layer.style.maskSize = '100% 100%';
    (layer.style as unknown as Record<string, string>).WebkitMaskSize = '100% 100%';
  }, [cursorX, cursorY, spotlightR]);

  return (
    <>
      <canvas
        ref={canvasRef}
        className="absolute inset-0 pointer-events-none"
        style={{ display: 'none' }}
      />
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
