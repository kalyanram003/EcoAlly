import { motion } from "framer-motion";
import { photos, src, srcSet, type PhotoKey } from "../landing/photos";
import { Logo } from "../../components/brand/Logo";

export { LogoMark as LeafMark } from "../../components/brand/Logo";

/** Small brand row shown above auth forms on phones and tablets. */
export function AuthBrand({ className = "" }: { className?: string }) {
  return (
    <div className={`lg:hidden flex items-center mb-8 ${className}`}>
      <Logo markClassName="w-10 h-10" textClassName="text-[1.7rem]" />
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
      <div className="relative z-10">
        <Logo variant="light" markClassName="w-11 h-11" textClassName="text-[1.8rem]" />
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
