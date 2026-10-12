import React from 'react';
import type { Detection } from '../data/detections';

interface DetectionBoxProps {
  detection: Detection;
}

const DetectionBox: React.FC<DetectionBoxProps> = ({ detection }) => {
  const { label, confidence, x, y, width, height } = detection;
  const pct = (confidence * 100).toFixed(1);

  return (
    <div
      className="absolute pointer-events-none z-40 group"
      style={{
        left: `${x}%`,
        top: `${y}%`,
        width: `${width}%`,
        height: `${height}%`,
      }}
    >
      {/* Main bounding rectangle */}
      <div className="absolute inset-0 border border-[#B8FF5A]/60 rounded-sm">
        {/* Corner accents — top left */}
        <div className="absolute -top-px -left-px w-3 h-3 border-t-2 border-l-2 border-[#B8FF5A] rounded-tl-sm" />
        {/* Corner accents — top right */}
        <div className="absolute -top-px -right-px w-3 h-3 border-t-2 border-r-2 border-[#B8FF5A] rounded-tr-sm" />
        {/* Corner accents — bottom left */}
        <div className="absolute -bottom-px -left-px w-3 h-3 border-b-2 border-l-2 border-[#B8FF5A] rounded-bl-sm" />
        {/* Corner accents — bottom right */}
        <div className="absolute -bottom-px -right-px w-3 h-3 border-b-2 border-r-2 border-[#B8FF5A] rounded-br-sm" />

        {/* Scan line effect */}
        <div className="absolute inset-x-0 top-0 bottom-0 overflow-hidden">
          <div className="scan-line absolute inset-x-0 h-[2px] bg-gradient-to-r from-transparent via-[#B8FF5A]/50 to-transparent" />
        </div>
      </div>

      {/* Label */}
      <div className="absolute -top-6 left-0 flex items-center gap-1.5">
        <span className="bg-[#B8FF5A] text-black text-[9px] font-semibold tracking-wider px-1.5 py-0.5 rounded-sm uppercase whitespace-nowrap">
          {label}
        </span>
        <span className="text-[#B8FF5A] text-[9px] font-mono whitespace-nowrap">
          {pct}%
        </span>
      </div>

      {/* Fill */}
      <div className="absolute inset-0 bg-[#B8FF5A]/[0.04] rounded-sm" />
    </div>
  );
};

export default DetectionBox;
