export default function EmbroideryPattern({ color = '#ffffff', opacity = 0.07, className }) {
  return (
    <svg className={className} width="100%" height="100%" aria-hidden="true" focusable="false">
      <defs>
        <pattern id="vez" width="56" height="56" patternUnits="userSpaceOnUse">
          <g fill="none" stroke={color} strokeWidth="1.4" opacity={opacity}>
            <path d="M28 6 42 20 28 34 14 20Z" />
            <path d="M28 13 35 20 28 27 21 20Z" />
            <path d="M28 34v8M24 38h8" />
            <path d="M0 48 8 56M8 48 0 56M48 48l8 8M56 48l-8 8" />
            <path d="M0 0l8 8M8 0 0 8M48 0l8 8M56 0l-8 8" />
          </g>
          <g fill={color} opacity={opacity * 1.6}>
            <rect x="26.5" y="18.5" width="3" height="3" transform="rotate(45 28 20)" />
            <circle cx="4" cy="52" r="1.2" />
            <circle cx="52" cy="4" r="1.2" />
          </g>
        </pattern>
      </defs>
      <rect width="100%" height="100%" fill="url(#vez)" />
    </svg>
  )
}
