/*
  EcoAlly logo
  The mark is a seedling with two seed leaves: one leaf green, one sunlight
  yellow. Two different leaves growing from one stem = allies growing together.
  The tile is the site's leaf shape (two round corners, two near-square ones).

  variant "dark"  : canopy tile, for light backgrounds (default)
  variant "light" : paper tile, for dark backgrounds
*/

type Variant = "dark" | "light";

const TILE = "M22 0H58a6 6 0 0 1 6 6V42C64 54.2 54.2 64 42 64H6a6 6 0 0 1-6-6V22C0 9.8 9.8 0 22 0Z";

export function LogoMark({
  className = "w-9 h-9",
  variant = "dark",
  title,
}: {
  className?: string;
  variant?: Variant;
  title?: string;
}) {
  const tile = variant === "dark" ? "#0d3b2c" : "#f3f5ec";
  const stem = variant === "dark" ? "#f3f5ec" : "#0d3b2c";
  const leafA = variant === "dark" ? "#5daf7a" : "#2e7d4f";
  return (
    <svg
      className={className}
      viewBox="0 0 64 64"
      role={title ? "img" : undefined}
      aria-label={title}
      aria-hidden={title ? undefined : true}
      focusable="false"
    >
      <path d={TILE} fill={tile} />
      <path d="M32 54V35" stroke={stem} strokeWidth="4" strokeLinecap="round" />
      <path d="M30.4 36.2C18.6 38.2 9.2 31.4 8.2 18.2c13.2-1.6 22.6 5.2 22.2 18Z" fill={leafA} />
      <path d="M33.6 33.6C33.2 19.2 42.4 9.6 56.4 9.4c.6 14.6-8.8 24.2-22.8 24.2Z" fill="#f5c431" />
      <path d="M34.2 33 48.6 17.2" stroke="#0d3b2c" strokeWidth="1.8" strokeLinecap="round" opacity=".5" />
      <path d="M29.8 35.4 15.8 22.4" stroke={variant === "dark" ? "#0d3b2c" : "#f3f5ec"} strokeWidth="1.8" strokeLinecap="round" opacity=".45" />
    </svg>
  );
}

/** Mark + wordmark. "Ally" takes the accent colour. */
export function Logo({
  variant = "dark",
  className = "",
  markClassName = "w-9 h-9",
  textClassName = "text-xl",
}: {
  variant?: Variant;
  className?: string;
  markClassName?: string;
  textClassName?: string;
}) {
  const ink = variant === "dark" ? "#13221a" : "#ffffff";
  const accent = variant === "dark" ? "#2e7d4f" : "#f5c431";
  return (
    <span className={`inline-flex items-center gap-2.5 ${className}`}>
      <LogoMark className={markClassName} variant={variant} />
      <span
        className={`leading-none ${textClassName}`}
        style={{ fontFamily: "var(--font-display)", fontWeight: 800, fontStretch: "84%", letterSpacing: "-0.035em", color: ink }}
      >
        Eco<span style={{ color: accent }}>Ally</span>
      </span>
    </span>
  );
}
