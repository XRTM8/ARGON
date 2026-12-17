import React, { useId } from 'react';

interface ArgonMarkProps {
  className?: string;
  size?: number;
  monochrome?: boolean;
  withTile?: boolean;
}

/**
 * Unified Monochrome Ring + A-Frame + Transfer Arrow emblem for ARGON
 * (synced with Android ic_launcher_foreground geometry).
 */
export const ArgonMark: React.FC<ArgonMarkProps> = ({
  className,
  size = 24,
  monochrome = false,
  withTile = false
}) => {
  const uid = useId();
  const bgId = `argon-bg-${uid}`;
  const strokeId = `argon-stroke-${uid}`;

  if (withTile) {
    return (
      <svg
        width={size}
        height={size}
        viewBox="0 0 108 108"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className={className}
        aria-hidden="true"
      >
        <defs>
          <linearGradient id={bgId} x1="12" y1="8" x2="96" y2="100" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#0B0C10" />
            <stop offset="100%" stopColor="#000000" />
          </linearGradient>
          <linearGradient id={strokeId} x1="0" y1="0" x2="108" y2="108" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0.22" />
            <stop offset="50%" stopColor="#FFFFFF" stopOpacity="0.09" />
            <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0.04" />
          </linearGradient>
        </defs>
        <rect width="108" height="108" rx="26" fill={monochrome ? 'var(--argon-surface, #14151B)' : `url(#${bgId})`} />
        <rect
          x="1.25"
          y="1.25"
          width="105.5"
          height="105.5"
          rx="24.75"
          stroke={monochrome ? 'var(--argon-border, rgba(255,255,255,0.12))' : `url(#${strokeId})`}
          strokeWidth="2"
        />
        <circle cx="54" cy="54" r="32" stroke="#2E323C" strokeWidth="2.4" />
        <path d="M54 32L73 73H64.5L54 49L43.5 73H35L54 32Z" fill="#FFFFFF" />
        <path d="M52 55H56V66H60.5L54 74L47.5 66H52V55Z" fill="#E0E0E0" />
      </svg>
    );
  }

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 108 108"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      aria-hidden="true"
    >
      <circle cx="54" cy="54" r="36" stroke="currentColor" strokeOpacity="0.22" strokeWidth="3.2" />
      <path d="M54 27L77 77H66.5L54 48.5L41.5 77H31L54 27Z" fill="currentColor" />
      <path d="M51.5 55H56.5V68H62L54 78L46 68H51.5V55Z" fill="currentColor" fillOpacity="0.82" />
    </svg>
  );
};

export default ArgonMark;
