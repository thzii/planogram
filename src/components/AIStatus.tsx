import React from 'react';

const AIStatus: React.FC = () => {
  return (
    <div className="flex items-center gap-2 text-xs font-medium tracking-wide">
      <span className="relative flex h-2 w-2">
        <span className="ai-pulse absolute inline-flex h-full w-full rounded-full bg-[#B8FF5A] opacity-75"></span>
        <span className="relative inline-flex rounded-full h-2 w-2 bg-[#B8FF5A]"></span>
      </span>
      <span className="text-white/80 uppercase tracking-[0.15em]">AI Online</span>
    </div>
  );
};

export default AIStatus;
