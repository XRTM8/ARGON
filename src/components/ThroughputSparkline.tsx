import React, { memo, useId } from 'react';

interface ThroughputSparklineProps {
  history: number[];
  className?: string;
  width?: number;
  height?: number;
  showBaseline?: boolean;
}

export const ThroughputSparkline: React.FC<ThroughputSparklineProps> = memo(({
  history,
  className = 'w-16 h-5',
  width = 64,
  height = 20,
  showBaseline = false
}) => {
  const gradId = useId();
  const len = history?.length || 0;

  let max = 0;
  for (let i = 0; i < len; i++) {
    const v = Number.isFinite(history[i]) && history[i] > 0 ? history[i] : 0;
    if (v > max) max = v;
  }

  if (len < 2 || max === 0) {
    if (!showBaseline) return null;
    const baseY = Math.max(2, height - 6);
    return (
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className={className}
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-hidden="true"
      >
        <line
          x1="0"
          y1={baseY}
          x2={width}
          y2={baseY}
          stroke="var(--argon-border-hover, #333333)"
          strokeWidth="1"
          strokeDasharray="4 4"
        />
      </svg>
    );
  }

  const usableHeight = height - 4;
  const invSpan = width / (len - 1);
  let pathD = '';
  for (let i = 0; i < len; i++) {
    const v = Number.isFinite(history[i]) && history[i] > 0 ? history[i] : 0;
    const x = (i * invSpan).toFixed(1);
    const y = (height - (v / max) * usableHeight - 2).toFixed(1);
    const pt = `${x},${y}`;
    pathD = i === 0 ? `M ${pt}` : `${pathD} L ${pt}`;
  }
  const areaD = `${pathD} L ${width},${height} L 0,${height} Z`;

  return (
    <svg
      viewBox={`0 0 ${width} ${height}`}
      className={className}
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id={gradId} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="var(--argon-accent, #F2F2F0)" stopOpacity="0.30" />
          <stop offset="100%" stopColor="var(--argon-accent, #F2F2F0)" stopOpacity="0.0" />
        </linearGradient>
      </defs>
      <path d={areaD} fill={`url(#${gradId})`} />
      <path
        d={pathD}
        stroke="var(--argon-accent, #F2F2F0)"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
});
