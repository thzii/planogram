import React from 'react';

interface SectionLabelProps {
  children: React.ReactNode;
  className?: string;
}

const SectionLabel: React.FC<SectionLabelProps> = ({ children, className = '' }) => {
  return (
    <span
      className={`inline-block text-[11px] tracking-[0.2em] font-medium text-[#B8FF5A] uppercase ${className}`}
    >
      {children}
    </span>
  );
};

export default SectionLabel;
