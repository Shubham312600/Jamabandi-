import type { CSSProperties } from 'react';

interface ArtworkProps {
  className?: string;
  celebrate?: boolean;
}

const SPARKLE_VECTORS: Array<{ sx: string; sy: string; delay: string; color: string }> = [
  { sx: '-24px', sy: '-22px', delay: '0ms', color: '#18B8F2' },
  { sx: '24px', sy: '-24px', delay: '40ms', color: '#FFD166' },
  { sx: '28px', sy: '4px', delay: '80ms', color: '#52EEFF' },
  { sx: '-28px', sy: '6px', delay: '50ms', color: '#3AA4ED' },
  { sx: '0px', sy: '-32px', delay: '20ms', color: '#FFFFFF' },
];

/**
 * Crisp royal-blue circular civic emblem styled to match the Jamabandi header reference.
 * Renders cleanly on transparent light-blue backgrounds with no dark square framing.
 */
export function HaryanaBlueEmblem({ className = 'h-11 w-11', celebrate = false }: ArtworkProps) {
  return (
    <span className={`relative inline-flex shrink-0 items-center justify-center ${className}`}>
      <svg
        aria-hidden="true"
        viewBox="0 0 64 64"
        fill="none"
        className={`h-full w-full ${celebrate ? 'animate-emblem-spin' : ''}`}
      >
      {/* Top crown/crest finial */}
      <path
        d="M32 4.5C33.4 4.5 34.4 5.5 34.4 6.8C34.4 7.7 33.9 8.5 33.1 8.8L34.5 11H29.5L30.9 8.8C30.1 8.5 29.6 7.7 29.6 6.8C29.6 5.5 30.6 4.5 32 4.5Z"
        fill="#0B5CA8"
      />
      {/* Left & right laurel/wheat wreath arcs */}
      <path
        d="M22.5 14C14.8 18.2 10 26.2 10 35C10 47.4 19.6 57.5 32 57.5C44.4 57.5 54 47.4 54 35C54 26.2 49.2 18.2 41.5 14"
        stroke="#0B5CA8"
        strokeWidth="2.4"
        strokeLinecap="round"
      />
      <path
        d="M24 18.5C18.1 21.8 14.5 28 14.5 35C14.5 44.7 22.3 52.5 32 52.5C41.7 52.5 49.5 44.7 49.5 35C49.5 28 45.9 21.8 40 18.5"
        stroke="#0B5CA8"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeDasharray="3 2.6"
      />
      {/* Wreath leaves */}
      {[195, 218, 240, 265, 290, 315, 340].map((deg) => {
        const rad = (deg * Math.PI) / 180;
        const x = 32 + Math.cos(rad) * 23;
        const y = 35 + Math.sin(rad) * 23;
        return (
          <circle
            key={`l-${deg}`}
            cx={x}
            cy={y}
            r="1.9"
            fill="#0B5CA8"
          />
        );
      })}
      {/* Upper rising arch emblem inside seal */}
      <path
        d="M21 35C21 28.9 25.9 24 32 24C38.1 24 43 28.9 43 35"
        stroke="#0B5CA8"
        strokeWidth="2"
        strokeLinecap="round"
      />
      <circle cx="32" cy="30" r="3.4" stroke="#0B5CA8" strokeWidth="1.8" fill="#E8F6FE" />
      {/* Base shield / water waves */}
      <path
        d="M19 37H45C44.1 43.2 38.6 47.5 32 47.5C25.4 47.5 19.9 43.2 19 37Z"
        fill="#E8F6FE"
        stroke="#0B5CA8"
        strokeWidth="1.9"
        strokeLinejoin="round"
      />
      <path
        d="M23.5 40.5C25.5 39.3 27.5 39.3 29.5 40.5C31.5 41.7 32.5 41.7 34.5 40.5C36.5 39.3 38.5 39.3 40.5 40.5"
        stroke="#0B5CA8"
        strokeWidth="1.5"
        strokeLinecap="round"
      />
      <path
        d="M25.5 44C27 43 28.5 43 30 44C31.5 45 32.5 45 34 44C35.5 43 37 43 38.5 44"
        stroke="#0B5CA8"
        strokeWidth="1.4"
        strokeLinecap="round"
      />
      {/* Top center arch dot */}
      <path
        d="M26 14.5H38L36 18.5H28L26 14.5Z"
        fill="#0B5CA8"
      />
      {/* Bottom ribbon curve */}
      <path
        d="M20.5 55.5C24.5 58.6 28.2 59.8 32 59.8C35.8 59.8 39.5 58.6 43.5 55.5"
        stroke="#0B5CA8"
        strokeWidth="2.1"
        strokeLinecap="round"
      />
      <circle cx="32" cy="12" r="1.4" fill="#E8F6FE" />
      </svg>
      {celebrate &&
        SPARKLE_VECTORS.map((sp, i) => (
          <span
            key={i}
            aria-hidden="true"
            style={
              {
                '--sx': sp.sx,
                '--sy': sp.sy,
                animationDelay: sp.delay,
                backgroundColor: sp.color,
              } as CSSProperties
            }
            className="animate-sparkle-burst pointer-events-none absolute left-1/2 top-1/2 h-2 w-2 -translate-x-1/2 -translate-y-1/2 rounded-full shadow-sm"
          />
        ))}
    </span>
  );
}

/**
 * Glossy blue-and-white friendly AI robot avatar matching the Home Assistant card reference.
 */
export function AiRobotAvatar({ className = 'h-[86px] w-[86px]', celebrate = false }: ArtworkProps) {
  return (
    <span className={`relative inline-flex shrink-0 items-center justify-center ${className}`}>
      <svg
        aria-hidden="true"
        viewBox="0 0 112 112"
        fill="none"
        className={`h-full w-full ${celebrate ? 'animate-robot-celebrate' : ''}`}
      >
      <defs>
        <radialGradient id="aiHaloOuter" cx="50%" cy="40%" r="55%">
          <stop offset="0%" stopColor="#E6F8FF" />
          <stop offset="72%" stopColor="#B8E7FC" />
          <stop offset="100%" stopColor="#9CD8F7" />
        </radialGradient>
        <radialGradient id="aiHaloInner" cx="50%" cy="35%" r="60%">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="70%" stopColor="#D7F1FE" />
          <stop offset="100%" stopColor="#A6DEF9" />
        </radialGradient>
        <linearGradient id="aiHeadGrad" x1="28" y1="22" x2="84" y2="74" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="65%" stopColor="#EEF8FF" />
          <stop offset="100%" stopColor="#CCE8FB" />
        </linearGradient>
        <linearGradient id="aiBodyGrad" x1="34" y1="74" x2="78" y2="104" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="60%" stopColor="#E5F4FD" />
          <stop offset="100%" stopColor="#B8DDF6" />
        </linearGradient>
        <linearGradient id="aiVisorGrad" x1="30" y1="36" x2="82" y2="66" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#0D55A8" />
          <stop offset="48%" stopColor="#043A82" />
          <stop offset="100%" stopColor="#022A63" />
        </linearGradient>
        <linearGradient id="aiEarGrad" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor="#2A9BF0" />
          <stop offset="100%" stopColor="#0760C2" />
        </linearGradient>
        <filter id="aiEyeGlow" x="-40%" y="-40%" width="180%" height="180%">
          <feGaussianBlur stdDeviation="2.6" result="blur" />
          <feMerge>
            <feMergeNode in="blur" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>
        <clipPath id="aiCircleClip">
          <circle cx="56" cy="56" r="46" />
        </clipPath>
      </defs>

      {/* Outer translucent glow ring */}
      <circle cx="56" cy="56" r="53" fill="url(#aiHaloOuter)" fillOpacity="0.65" />
      <circle cx="56" cy="56" r="47.5" fill="url(#aiHaloInner)" stroke="#FFFFFF" strokeWidth="2.4" />

      <g clipPath="url(#aiCircleClip)">
        {/* Subtle inner shoulder glow */}
        <ellipse cx="56" cy="96" rx="34" ry="18" fill="#7AC8F3" fillOpacity="0.35" />

        {/* Torso & shoulders */}
        <path
          d="M27 104C27 86.5 39 75 56 75C73 75 85 86.5 85 104"
          fill="url(#aiBodyGrad)"
          stroke="#9CCBF0"
          strokeWidth="1.5"
        />
        {/* Shoulders curved blue trim */}
        <path
          d="M36 96C38 86 46 80 56 80C66 80 74 86 76 96"
          fill="#CBE8FC"
          fillOpacity="0.6"
        />
        {/* Chest plate indicator */}
        <rect x="46" y="83" width="20" height="15" rx="6" fill="#0B5CA8" />
        <rect x="49" y="86" width="14" height="9" rx="4" fill="#18B8F2" fillOpacity="0.88" />
        <circle cx="56" cy="90.5" r="2.2" fill="#FFFFFF" />

        {/* Neck */}
        <rect x="47" y="69" width="18" height="9" rx="4" fill="#A9D2EE" />

        {/* Left & right ear headphones */}
        <rect x="19" y="42" width="11" height="22" rx="5.5" fill="#EAF6FF" stroke="#8CC2EA" strokeWidth="1.5" />
        <rect x="21" y="46" width="5" height="14" rx="2.5" fill="url(#aiEarGrad)" />
        <rect x="82" y="42" width="11" height="22" rx="5.5" fill="#EAF6FF" stroke="#8CC2EA" strokeWidth="1.5" />
        <rect x="86" y="46" width="5" height="14" rx="2.5" fill="url(#aiEarGrad)" />

        {/* Top headset arc */}
        <path
          d="M27 42C29 22 41 16 56 16C71 16 83 22 85 42"
          stroke="#8CC7F0"
          strokeWidth="3.8"
          strokeLinecap="round"
        />
        {/* Top blue visor crest highlight */}
        <path
          d="M33 34C36 22 45 18 56 18C67 18 76 22 79 34"
          stroke="#FFFFFF"
          strokeWidth="2.4"
          strokeLinecap="round"
          opacity="0.85"
        />

        {/* Robot Head */}
        <rect
          x="26"
          y="23"
          width="60"
          height="50"
          rx="23"
          fill="url(#aiHeadGrad)"
          stroke="#9CCBF0"
          strokeWidth="1.6"
        />
        {/* Gloss highlight on forehead */}
        <ellipse cx="48" cy="29.5" rx="14" ry="4.5" fill="#FFFFFF" opacity="0.88" />

        {/* Dark Navy Visor */}
        <rect
          x="32"
          y="36"
          width="48"
          height="29"
          rx="13.5"
          fill="url(#aiVisorGrad)"
          stroke="#5EB8F5"
          strokeWidth="1.5"
        />
        {/* Inner glossy visor reflection */}
        <path
          d="M38 43C42 39 51 38 61 39"
          stroke="#6ED3FF"
          strokeWidth="2"
          strokeLinecap="round"
          opacity="0.45"
        />

        {/* Glowing Cyan Eyes */}
        <g filter="url(#aiEyeGlow)">
          <rect x="41" y="45" width="11" height="8.5" rx="4.25" fill="#52EEFF" />
          <rect x="60" y="45" width="11" height="8.5" rx="4.25" fill="#52EEFF" />
        </g>
        <circle cx="44.2" cy="47.5" r="1.7" fill="#FFFFFF" opacity="0.92" />
        <circle cx="63.2" cy="47.5" r="1.7" fill="#FFFFFF" opacity="0.92" />

        {/* Tiny friendly cyan smile dot/arc */}
        <path
          d="M52 58.2C53.6 59.8 58.4 59.8 60 58.2"
          stroke="#52EEFF"
          strokeWidth="1.8"
          strokeLinecap="round"
          opacity="0.72"
        />
      </g>
      </svg>
      {celebrate &&
        SPARKLE_VECTORS.map((sp, i) => (
          <span
            key={i}
            aria-hidden="true"
            style={
              {
                '--sx': sp.sx,
                '--sy': sp.sy,
                animationDelay: sp.delay,
                backgroundColor: sp.color,
              } as CSSProperties
            }
            className="animate-sparkle-burst pointer-events-none absolute left-1/2 top-1/2 h-2 w-2 -translate-x-1/2 -translate-y-1/2 rounded-full shadow-sm"
          />
        ))}
    </span>
  );
}

/**
 * Very subtle pale swooping curve across the lower-left ice-blue background area.
 */
export function SoftBlueBackgroundCurve() {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 430 340"
      preserveAspectRatio="none"
      className="pointer-events-none absolute inset-x-0 bottom-0 h-[340px] w-full opacity-90 dark:opacity-20"
    >
      <path
        d="M-10 190C80 120 195 16 440 0L440 340L-10 340Z"
        fill="url(#softCurveFill)"
      />
      <path
        d="M-10 205C90 140 205 150 440 128"
        stroke="#FFFFFF"
        strokeWidth="12"
        strokeOpacity="0.62"
        fill="none"
      />
      <defs>
        <linearGradient id="softCurveFill" x1="0" y1="0" x2="0" y2="340" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#BFE4FB" stopOpacity="0.48" />
          <stop offset="55%" stopColor="#D8F0FE" stopOpacity="0.34" />
          <stop offset="100%" stopColor="#EDF8FF" stopOpacity="0.55" />
        </linearGradient>
      </defs>
    </svg>
  );
}

/**
 * Compact 4-color Google "G" emblem used in the Gemini model selector pill.
 */
export function GoogleGMark({ className = 'h-4 w-4' }: { className?: string }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 24 24"
      className={`shrink-0 ${className}`}
    >
      <path
        fill="#4285F4"
        d="M23.49 12.27c0-.79-.07-1.54-.19-2.27H12v4.51h6.47c-.29 1.48-1.14 2.73-2.4 3.58v3h3.86c2.26-2.09 3.56-5.17 3.56-8.82z"
      />
      <path
        fill="#34A853"
        d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.86-3c-1.08.72-2.45 1.16-4.07 1.16-3.13 0-5.78-2.11-6.73-4.96H1.29v3.09C3.26 21.3 7.31 24 12 24z"
      />
      <path
        fill="#FBBC05"
        d="M5.27 14.29c-.25-.72-.38-1.49-.38-2.29s.14-1.57.38-2.29V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.98-3.09z"
      />
      <path
        fill="#EA4335"
        d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.98 3.09c.95-2.85 3.6-4.96 6.73-4.96z"
      />
    </svg>
  );
}
