const STARS: ReadonlyArray<readonly [number, number, number]> = [
  [48, 62, 1.2], [132, 148, 0.8], [210, 40, 1], [296, 118, 0.7], [372, 66, 1.3], [468, 30, 0.8],
  [540, 132, 1], [86, 246, 0.7], [182, 300, 1.1], [520, 262, 0.8], [36, 388, 0.9], [566, 372, 1.2],
  [118, 452, 0.7], [452, 196, 0.7], [330, 214, 0.9], [258, 372, 0.6], [578, 486, 0.7], [24, 170, 0.7],
];

export function SignInArt() {
  return (
    <svg className="sign-in-art" viewBox="0 0 600 800" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      <defs>
        <linearGradient id="art-sky" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#05080c" />
          <stop offset="1" stopColor="#0d1826" />
        </linearGradient>
        <radialGradient id="art-earth" cx="0.38" cy="0.1" r="0.9">
          <stop offset="0" stopColor="#1d3a58" />
          <stop offset="0.55" stopColor="#12263b" />
          <stop offset="1" stopColor="#0a1521" />
        </radialGradient>
        <linearGradient id="art-beam" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#6cb6ff" stopOpacity="0.4" />
          <stop offset="1" stopColor="#6cb6ff" stopOpacity="0.03" />
        </linearGradient>
        <clipPath id="art-globe">
          <circle cx="300" cy="1180" r="640" />
        </clipPath>
      </defs>

      <rect width="600" height="800" fill="url(#art-sky)" />
      {STARS.map(([x, y, r]) => (
        <circle key={`${x}-${y}`} cx={x} cy={y} r={r} fill="#dbe3ec" opacity="0.7" />
      ))}

      <circle cx="300" cy="1180" r="648" fill="#6cb6ff" opacity="0.08" />
      <circle cx="300" cy="1180" r="640" fill="url(#art-earth)" stroke="#6cb6ff" strokeOpacity="0.55" strokeWidth="1.5" />
      <g clipPath="url(#art-globe)" fill="none" stroke="#6cb6ff" strokeOpacity="0.16">
        <ellipse cx="300" cy="1180" rx="640" ry="560" />
        <ellipse cx="300" cy="1180" rx="640" ry="470" />
        <ellipse cx="300" cy="1180" rx="640" ry="380" />
        <ellipse cx="300" cy="1180" rx="120" ry="640" />
        <ellipse cx="300" cy="1180" rx="270" ry="640" />
        <ellipse cx="300" cy="1180" rx="430" ry="640" />
      </g>

      <path d="M352 196 L250 640 L448 668 Z" fill="url(#art-beam)" />
      <path
        d="M262 636 L330 612 L428 630 L452 676 L384 706 L282 690 Z"
        fill="#ff6b5e"
        fillOpacity="0.16"
        stroke="#ff6b5e"
        strokeWidth="1.5"
        strokeDasharray="7 5"
      />
      <circle cx="356" cy="660" r="4" fill="#ffd24a" />
      <circle cx="356" cy="660" r="11" fill="none" stroke="#ffd24a" strokeOpacity="0.6" />

      <path d="M-40 330 Q300 40 640 300" fill="none" stroke="#9aa7b8" strokeOpacity="0.4" strokeDasharray="2 7" />

      <g transform="translate(352 186) rotate(-14)">
        <g fill="#1d4f82" stroke="#6cb6ff" strokeWidth="1.2">
          <rect x="-92" y="-15" width="62" height="30" />
          <rect x="30" y="-15" width="62" height="30" />
        </g>
        <g stroke="#6cb6ff" strokeOpacity="0.6">
          <path d="M-76.5 -15 V15 M-61 -15 V15 M-45.5 -15 V15 M-92 0 H-30" />
          <path d="M45.5 -15 V15 M61 -15 V15 M76.5 -15 V15 M30 0 H92" />
          <path d="M-30 0 H-20 M20 0 H30" strokeWidth="2" />
        </g>
        <rect x="-20" y="-24" width="40" height="48" rx="3" fill="#dbe3ec" />
        <rect x="-13" y="-17" width="26" height="12" fill="#9aa7b8" />
        <path d="M-14 24 Q0 46 14 24 Z" fill="#9aa7b8" />
        <path d="M0 -24 V-40" stroke="#dbe3ec" strokeWidth="1.5" />
        <circle cx="0" cy="-42" r="2.5" fill="#ffd24a" />
      </g>
    </svg>
  );
}
