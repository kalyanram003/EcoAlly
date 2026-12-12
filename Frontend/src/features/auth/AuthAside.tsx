import { motion } from "framer-motion";
import { photos, src, srcSet, type PhotoKey } from "../landing/photos";

export const LeafMark = ({ className = "w-8 h-8" }: { className?: string }) => (
  <svg className={className} viewBox="0 0 64 64" aria-hidden="true" focusable="false">
    <rect width="64" height="64" rx="18" fill="#0d3b2c" />
    <path d="M14 50C14 28 28 14 50 14c0 22-14 36-36 36Z" fill="#f5c431" />
    <path d="M18 46 40 24" stroke="#0d3b2c" strokeWidth="3.5" strokeLinecap="round" />
  </svg>
);

/** Small brand row shown above auth forms on phones and tablets. */
export function AuthBrand({ className = "" }: { className?: string }) {
  return (
    <div className={`lg:hidden flex items-center gap-2 mb-8 ${className}`}>
      <LeafMark />
      <span className="text-2xl text-gray-900" style={{ fontFamily: "var(--font-display)" }}>EcoAlly</span>
    </div>
  );
}

interface AuthAsideProps {
  title: string;
  text: string;
  photo: PhotoKey;
  alt: string;
  chips?: string[];
}

/** Desktop-only brand panel: canopy field, leaf-framed photo, giant wordmark. */
export function AuthAside({ title, text, photo, alt, chips = [] }: AuthAsideProps) {
  const p = photos[photo];
  return (
    <aside className="hidden lg:flex flex-col w-[44%] max-w-[44rem] relative overflow-hidden bg-[var(--canopy)] text-white p-10 xl:p-14 sticky top-0 h-screen">
      <div className="relative z-10 flex items-center gap-3">
        <LeafMark className="w-10 h-10" />
        <span className="text-2xl" style={{ fontFamily: "var(--font-display)" }}>EcoAlly</span>
      </div>

      <motion.figure
        initial={{ opacity: 0, y: 40, rotate: 2 }}
        animate={{ opacity: 1, y: 0, rotate: -1.5 }}
        transition={{ duration: 0.9, ease: [0.16, 1, 0.3, 1] }}
        className="relative z-10 mt-8 mb-6 overflow-hidden border-[6px] border-white/90 shadow-2xl self-end w-[72%] aspect-[4/3] bg-[var(--canopy-2)]"
        style={{ borderRadius: "var(--leaf-lg)" }}
      >
        <img
          src={src(photo)}
          srcSet={srcSet(photo)}
          sizes="32vw"
          width={p.w}
          height={p.h}
          alt={alt}
          className="w-full h-full object-cover"
        />
      </motion.figure>

      <div className="relative z-10 mt-auto">
        <motion.h2
          initial={{ opacity: 0, y: 24 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.8, delay: 0.1, ease: [0.16, 1, 0.3, 1] }}
          className="text-4xl xl:text-6xl leading-[0.95] mb-5"
          style={{ fontFamily: "var(--font-display)" }}
        >
          {title}
        </motion.h2>
        <p className="text-white/80 text-lg leading-relaxed max-w-md">{text}</p>
        {chips.length > 0 && (
          <ul className="flex flex-wrap gap-2 mt-6">
            {chips.map((c) => (
              <li key={c} className="rounded-full px-3.5 py-1.5 text-sm font-semibold ring-1 ring-white/40">{c}</li>
            ))}
          </ul>
        )}
      </div>

      <p
        aria-hidden="true"
        className="pointer-events-none select-none absolute -left-2 -bottom-[0.18em] text-[11vw] leading-none text-white/[0.06] whitespace-nowrap"
        style={{ fontFamily: "var(--font-display)", fontWeight: 800 }}
      >
        EcoAlly
      </p>
    </aside>
  );
}
