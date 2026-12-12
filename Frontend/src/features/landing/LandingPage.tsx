import React, { useLayoutEffect, useRef, useState } from "react";
import { gsap } from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { SplitText } from "gsap/SplitText";
import Lenis from "lenis";
import { Menu, X } from "lucide-react";
import { LogoMark } from "../../components/brand/Logo";
import { photos, src, srcSet, type PhotoKey } from "./photos";
import "./landing.css";

gsap.registerPlugin(ScrollTrigger, SplitText);

interface LandingPageProps {
  onGetStarted: () => void;
  onLogin: () => void;
}

/* ---------- Content (facts only from the product itself) ---------- */

const ALT: Record<PhotoKey, string> = {
  seedling: "Two hands cupping a young seedling in dark soil",
  sunforest: "Morning sunlight streaming through a forest",
  canopy: "Looking up into a green tree canopy",
  stream: "A clear stream running through a pine forest",
  river: "A winding river between grass and forest",
  ranger: "Children looking closely at a leaf with a park ranger",
  planting: "Two volunteers planting a young tree in tall grass",
  "kids-seedling": "School pupils planting a seedling together",
  "kids-dig": "Children digging soil to plant a tree on a river bank",
  pupils: "A group of school pupils in yellow uniforms holding seedlings",
  "school-plant": "Students and a teacher planting trees in a school garden",
  litter: "Volunteers in hi-vis vests picking up litter along a road",
  beach: "People collecting rubbish from the sand on a beach clean-up",
  bee: "A honey bee gathering pollen on a red and yellow flower",
  monarch: "A monarch butterfly feeding on pink flowers",
  fieldtrip: "Students on a field trip walking by a river",
  "girl-plant": "A student planting a sapling next to a school wall",
};

const FEATURES = [
  {
    tone: "river",
    name: "Quizzes",
    desc: "Short quizzes on climate, waste, water and wildlife. Every right answer earns eco-points, and the results go straight to your teacher.",
    tags: ["Eco-points", "Instant results", "Set by teachers"],
    photo: "ranger" as PhotoKey,
  },
  {
    tone: "sun",
    name: "Challenges",
    desc: "Real tasks outside the classroom: plant something, sort the recycling, clean up a street. Upload a photo as proof and your teacher approves it.",
    tags: ["Photo proof", "Teacher review", "Bonus points"],
    photo: "litter" as PhotoKey,
  },
  {
    tone: "fern",
    name: "Quests",
    desc: "Step-by-step quests that move through a topic in phases, from a first lesson to a habit you keep. Daily streaks keep the momentum going.",
    tags: ["Phases", "Daily streaks", "Streak shields"],
    photo: "school-plant" as PhotoKey,
  },
  {
    tone: "monarch",
    name: "Maps",
    desc: "The Eco Map pins verified eco-actions and the species found near you. The Awake Map lets you report a local environmental problem and follow it until it is fixed.",
    tags: ["Eco Map", "Awake Map", "Species found"],
    photo: "bee" as PhotoKey,
  },
  {
    tone: "canopy",
    name: "Rewards",
    desc: "Spend the coins you earn in the store on avatars and badges, collect achievements, and climb the class leaderboard with your friends.",
    tags: ["Store", "Badges", "Leaderboard"],
    photo: "pupils" as PhotoKey,
  },
];

const STEPS = [
  { title: "Pick your role", text: "Sign up as a student, a teacher or a school admin. Each role opens its own dashboard." },
  { title: "Learn and play", text: "Take quizzes, open learning materials and follow quests. Points, streaks and badges show how far you have come." },
  { title: "Do it for real", text: "Go outside, complete a challenge and upload a photo. Once your teacher approves it, the points are yours." },
];

const WALL: { k: PhotoKey; shape: "leaf" | "circle" | "wide" | "tall"; cap: string }[] = [
  { k: "kids-dig", shape: "wide", cap: "Planting on a river bank" },
  { k: "monarch", shape: "circle", cap: "Learning the species near school" },
  { k: "girl-plant", shape: "tall", cap: "One sapling, one challenge" },
  { k: "fieldtrip", shape: "leaf", cap: "Field trips count too" },
  { k: "beach", shape: "wide", cap: "Beach clean-up, with photo proof" },
  { k: "stream", shape: "tall", cap: "Clean water quiz, then the real stream" },
  { k: "kids-seedling", shape: "leaf", cap: "Seedlings for the school yard" },
  { k: "river", shape: "wide", cap: "Mapping the river walk" },
  { k: "planting", shape: "circle", cap: "A tree planted, approved, counted" },
  { k: "canopy", shape: "tall", cap: "Look up: the canopy quest" },
  { k: "sunforest", shape: "wide", cap: "Morning in the school forest" },
  { k: "ranger", shape: "leaf", cap: "Questions answered outdoors" },
];

const CREDIT_ORDER = Object.keys(photos) as PhotoKey[];

const LICENCE_URL: Record<string, string> = {
  "CC BY-SA 4.0": "https://creativecommons.org/licenses/by-sa/4.0/",
  "CC BY-SA 3.0": "https://creativecommons.org/licenses/by-sa/3.0/",
  "CC BY-SA 2.0": "https://creativecommons.org/licenses/by-sa/2.0/",
  "CC BY 4.0": "https://creativecommons.org/licenses/by/4.0/",
  "CC BY 3.0": "https://creativecommons.org/licenses/by/3.0/",
  "CC BY 2.0": "https://creativecommons.org/licenses/by/2.0/",
  "CC0": "https://creativecommons.org/publicdomain/zero/1.0/",
};

/* ---------- Small pieces ---------- */

function Photo({ k, sizes, eager, className }: { k: PhotoKey; sizes: string; eager?: boolean; className?: string }) {
  const p = photos[k];
  return (
    <img
      className={className}
      src={src(k)}
      srcSet={srcSet(k)}
      sizes={sizes}
      width={p.w}
      height={p.h}
      alt={ALT[k]}
      loading={eager ? "eager" : "lazy"}
      decoding="async"
      data-photo={eager ? undefined : ""}
      onLoad={(e) => { e.currentTarget.dataset.loaded = "true"; }}
      onError={(e) => { e.currentTarget.dataset.loaded = "true"; }}
      {...(eager ? { fetchpriority: "high" } : {})}
    />
  );
}

function RollLink({ label, onClick }: { label: string; onClick: () => void }) {
  return (
    <button type="button" className="eco-roll" onClick={onClick}>
      <span className="eco-roll__clip">
        <span className="eco-roll__in" data-label={label}>{label}</span>
      </span>
    </button>
  );
}

/* Run below-the-fold animation setup when the browser is idle, then refresh once. */
function makeIdleQueue() {
  let pending = 0;
  const ids: number[] = [];
  const whenIdle = (fn: () => void) =>
    "requestIdleCallback" in window
      ? ids.push((window as any).requestIdleCallback(fn, { timeout: 1200 }))
      : ids.push(window.setTimeout(fn, 120));
  return {
    add(fn: () => void) {
      pending++;
      whenIdle(() => {
        try { fn(); } finally { if (--pending === 0) whenIdle(() => ScrollTrigger.refresh()); }
      });
    },
    cancel() {
      ids.forEach((id) => ("cancelIdleCallback" in window ? (window as any).cancelIdleCallback(id) : clearTimeout(id)));
    },
  };
}

/* ======================================================================== */

export const LandingPage: React.FC<LandingPageProps> = ({ onGetStarted, onLogin }) => {
  const root = useRef<HTMLDivElement>(null);
  const lenisRef = useRef<Lenis | null>(null);
  const menuRef = useRef<HTMLDialogElement>(null);
  const creditsRef = useRef<HTMLDialogElement>(null);
  const [scrolled, setScrolled] = useState(false);
  const [barHidden, setBarHidden] = useState(false);

  const go = (id: string) => {
    menuRef.current?.close();
    const el = document.getElementById(id);
    if (!el) return;
    if (lenisRef.current) lenisRef.current.scrollTo(el, { offset: id === "top" ? 0 : -8 });
    else el.scrollIntoView({ behavior: "smooth" });
  };

  const leave = (fn: () => void) => () => {
    menuRef.current?.close();
    window.scrollTo(0, 0);
    fn();
  };

  const openDialog = (d: HTMLDialogElement | null) => {
    if (!d) return;
    lenisRef.current?.stop();
    d.showModal();
  };

  const openMenu = (e: React.MouseEvent<HTMLButtonElement>) => {
    const r = e.currentTarget.getBoundingClientRect();
    menuRef.current?.style.setProperty("--mx", `${r.left + r.width / 2}px`);
    menuRef.current?.style.setProperty("--my", `${r.top + r.height / 2}px`);
    openDialog(menuRef.current);
  };

  /* Header state + phone action bar */
  useLayoutEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 40);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    const hideAt = root.current?.querySelectorAll(".eco-finale, .eco-foot");
    const seen = new Set<Element>();
    const io = new IntersectionObserver((entries) => {
      entries.forEach((en) => (en.isIntersecting ? seen.add(en.target) : seen.delete(en.target)));
      setBarHidden(seen.size > 0 || window.scrollY < 200);
    });
    hideAt?.forEach((el) => io.observe(el));
    const onBarScroll = () => setBarHidden(seen.size > 0 || window.scrollY < 200);
    window.addEventListener("scroll", onBarScroll, { passive: true });
    onBarScroll();
    return () => {
      window.removeEventListener("scroll", onScroll);
      window.removeEventListener("scroll", onBarScroll);
      io.disconnect();
    };
  }, []);

  /* Photos: load the below-the-fold ones while idle, so moving photos never arrive empty */
  useLayoutEffect(() => {
    const el = root.current!;
    el.querySelectorAll<HTMLImageElement>("img[data-photo]").forEach((img) => {
      if (img.complete && img.naturalWidth > 0) img.dataset.loaded = "true";
    });
    let idleId = 0;
    const warm = () => {
      const run = () =>
        el.querySelectorAll<HTMLImageElement>('img[loading="lazy"]').forEach((img) => { img.loading = "eager"; });
      idleId = "requestIdleCallback" in window
        ? (window as any).requestIdleCallback(run, { timeout: 2500 })
        : window.setTimeout(run, 800);
    };
    if (document.readyState === "complete") warm();
    else window.addEventListener("load", warm, { once: true });
    return () => {
      window.removeEventListener("load", warm);
      if ("cancelIdleCallback" in window) (window as any).cancelIdleCallback(idleId);
      clearTimeout(idleId);
    };
  }, []);

  /* Dialogs: resume smooth scroll when any closes */
  useLayoutEffect(() => {
    const ds = [menuRef.current, creditsRef.current];
    const onClose = () => {
      lenisRef.current?.start();
    };
    ds.forEach((d) => d?.addEventListener("close", onClose));
    return () => ds.forEach((d) => d?.removeEventListener("close", onClose));
  }, []);

  /* Motion */
  useLayoutEffect(() => {
    const el = root.current!;
    const q = <T extends Element = HTMLElement>(s: string) => el.querySelector(s) as T | null;
    const qa = <T extends Element = HTMLElement>(s: string) => Array.from(el.querySelectorAll(s)) as T[];
    const idle = makeIdleQueue();
    const introDone = window.setTimeout(() => document.documentElement.classList.remove("intro"), 3200);
    const mm = gsap.matchMedia();

    const ctx = gsap.context(() => {
      mm.add("(prefers-reduced-motion: no-preference)", () => {
        /* Smooth scroll */
        const lenis = new Lenis({ lerp: 0.12, wheelMultiplier: 1 });
        lenisRef.current = lenis;
        lenis.on("scroll", ScrollTrigger.update);
        const tick = (t: number) => lenis.raf(t * 1000);
        gsap.ticker.add(tick);
        gsap.ticker.lagSmoothing(0);
        return () => {
          gsap.ticker.remove(tick);
          lenis.destroy();
          lenisRef.current = null;
        };
      });

      /* 1. Hero: the leaf photo opens to full screen, the giant word widens and drifts */
      mm.add(
        "(min-width: 60rem) and (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)",
        () => {
          const hero = q(".eco-hero")!;
          hero.classList.add("is-stage");
          const frame = q(".eco-hero__frame")!;
          const img = q(".eco-hero__frame img")!;
          const word = q(".eco-hero__word")!;
          const copy = q(".eco-hero__copy")!;
          const tag = q(".eco-hero__tag")!;
          const after = q(".eco-hero__after p")!;

          const tl = gsap.timeline({
            defaults: { ease: "none" },
            scrollTrigger: { trigger: hero, start: "top top", end: "bottom bottom", scrub: 0.6 },
          });
          tl.fromTo(frame, { "--ct": 16, "--cr": 6, "--cb": 6, "--cl": 54, "--r1": 9, "--r2": 1 },
                           { "--ct": 0, "--cr": 0, "--cb": 0, "--cl": 0, "--r1": 0, "--r2": 0, duration: 1, ease: "power2.inOut" }, 0)
            .fromTo(img, { scale: 1.12 }, { scale: 1, duration: 1 }, 0)
            .fromTo(word, { "--wdth": 92, yPercent: 0, scale: 1 }, { "--wdth": 100, yPercent: -70, scale: 1.18, duration: 1 }, 0)
            .to(copy, { autoAlpha: 0, y: -80, duration: 0.45, ease: "power1.in" }, 0)
            .to(tag, { autoAlpha: 0, duration: 0.2 }, 0)
            .fromTo(after, { autoAlpha: 0, y: 50 }, { autoAlpha: 1, y: 0, duration: 0.3, ease: "power2.out" }, 0.72)
            .to({}, { duration: 0.15 });

          /* Mouse parallax: photo one way, word the other */
          const px = gsap.quickTo(img, "x", { duration: 0.8, ease: "power3" });
          const wx = gsap.quickTo(word, "x", { duration: 1.1, ease: "power3" });
          const onMove = (e: PointerEvent) => {
            const n = e.clientX / window.innerWidth - 0.5;
            px(n * 22);
            wx(n * -36);
          };
          window.addEventListener("pointermove", onMove);
          return () => {
            window.removeEventListener("pointermove", onMove);
            hero.classList.remove("is-stage");
          };
        }
      );

      /* 2. Statement: words fill in as you read, photos drift at different speeds */
      mm.add("(prefers-reduced-motion: no-preference)", (mctx) => {
        let split: SplitText | null = null;
        idle.add(() => mctx.add(() => {
          const sec = q(".eco-statement")!;
          const text = q(".eco-statement__text")!;
          sec.classList.add("is-fill");
          split = SplitText.create(text, { type: "words", wordsClass: "word", aria: "none" });
          const tl = gsap.timeline({
            scrollTrigger: { trigger: text, start: "top 80%", end: "bottom 40%", scrub: 0.4 },
          });
          split.words.forEach((w, i) => {
            const accent = !!(w as HTMLElement).closest("em");
            tl.to(w, { color: accent ? "#f5c431" : "#ffffff", duration: 0.3, ease: "none" }, i * 0.1);
          });
          const k = window.innerWidth < 768 ? 0.3 : 1;
          qa(".eco-float").forEach((f) => {
            const s = Number(f.dataset.speed || 1) * k;
            gsap.fromTo(f, { y: 90 * s }, {
              y: -90 * s, ease: "none",
              scrollTrigger: { trigger: sec, start: "top bottom", end: "bottom top", scrub: true },
            });
          });
        }));
        return () => {
          split?.revert();
          q(".eco-statement")?.classList.remove("is-fill");
        };
      });

      /* 3. Features: one stage, colour follows the feature, names roll letter by letter */
      mm.add("(min-width: 48rem) and (prefers-reduced-motion: no-preference)", (mctx) => {
        const splits: SplitText[] = [];
        idle.add(() => mctx.add(() => {
          const sec = q(".eco-features")!;
          sec.classList.add("is-stage");
          const stage = q(".eco-features__stage")!;
          const items = qa(".eco-feature");
          const dots = qa(".eco-features__dots span");
          const tones = items.map((it) => {
            const cs = getComputedStyle(it);
            return { bg: cs.getPropertyValue("--bg").trim(), fg: cs.getPropertyValue("--fg").trim() };
          });
          const parts = items.map((it) => {
            const name = it.querySelector(".eco-feature__name") as HTMLElement;
            const s = SplitText.create(name, { type: "chars", mask: "chars", aria: "auto" });
            splits.push(s);
            return {
              chars: s.chars,
              body: it.querySelectorAll(".eco-feature__desc, .eco-feature__list"),
              photo: it.querySelector(".eco-feature__photo") as HTMLElement,
            };
          });

          gsap.set(stage, { backgroundColor: tones[0].bg, color: tones[0].fg });
          parts.forEach((p, i) => {
            if (i === 0) return;
            gsap.set(p.chars, { yPercent: 110 });
            gsap.set(p.body, { autoAlpha: 0, y: 30 });
            gsap.set(p.photo, { y: window.innerHeight * 1.1, rotation: i % 2 ? 6 : -5 });
          });

          const setDot = (n: number) => dots.forEach((d, i) => d.classList.toggle("is-on", i === n));
          setDot(0);
          const tl = gsap.timeline({
            defaults: { ease: "none" },
            scrollTrigger: {
              trigger: q(".eco-features__track"), start: "top top", end: "bottom bottom", scrub: 0.6,
              onUpdate: (self) => setDot(Math.min(items.length - 1, Math.floor(self.progress * items.length))),
            },
          });
          tl.to({}, { duration: 0.35 });
          for (let i = 1; i < parts.length; i++) {
            const at = tl.duration();
            const prev = parts[i - 1], cur = parts[i];
            tl.to(stage, { backgroundColor: tones[i].bg, color: tones[i].fg, duration: 0.5 }, at)
              .to(prev.chars, { yPercent: -110, stagger: 0.02, duration: 0.35, ease: "power2.in" }, at)
              .to(prev.body, { autoAlpha: 0, y: -24, duration: 0.25 }, at)
              .to(cur.chars, { yPercent: 0, stagger: 0.025, duration: 0.4, ease: "power3.out" }, at + 0.25)
              .to(cur.body, { autoAlpha: 1, y: 0, duration: 0.3 }, at + 0.4)
              .to(cur.photo, { y: 0, rotation: i % 2 ? 2.5 : -2, duration: 0.6, ease: "power2.out" }, at + 0.1);
            for (let j = 0; j < i; j++) {
              const depth = i - j;
              tl.to(parts[j].photo, { scale: 1 - depth * 0.06, yPercent: -depth * 6, autoAlpha: depth > 2 ? 0 : 1, duration: 0.5 }, at + 0.1);
            }
            tl.to({}, { duration: 0.45 });
          }
        }));
        return () => {
          splits.forEach((s) => s.revert());
          q(".eco-features")?.classList.remove("is-stage");
        };
      });

      /* 4. Steps: the rail draws and each dot fills when reached */
      mm.add("(prefers-reduced-motion: no-preference)", (mctx) => {
        idle.add(() => mctx.add(() => {
          const sec = q(".eco-steps")!;
          sec.classList.add("is-draw");
          gsap.fromTo(q(".eco-steps__rail span"), { scaleY: 0 }, {
            scaleY: 1, ease: "none",
            scrollTrigger: { trigger: q(".eco-steps__list"), start: "top 62%", end: "bottom 62%", scrub: 0.3 },
          });
          qa(".eco-step").forEach((s) =>
            ScrollTrigger.create({
              trigger: s, start: "top 64%",
              onEnter: () => s.classList.add("is-reached"),
              onLeaveBack: () => s.classList.remove("is-reached"),
            })
          );
          gsap.fromTo(q(".eco-steps__photo img"), { yPercent: -6, scale: 1.12 }, {
            yPercent: 6, ease: "none",
            scrollTrigger: { trigger: q(".eco-steps__photo"), start: "top bottom", end: "bottom top", scrub: true },
          });
        }));
        return () => {
          q(".eco-steps")?.classList.remove("is-draw");
          qa(".eco-step").forEach((s) => s.classList.remove("is-reached"));
        };
      });

      /* 5. Teacher cards sink back as the next one arrives */
      mm.add("(prefers-reduced-motion: no-preference)", (mctx) => {
        idle.add(() => mctx.add(() => {
          const cards = qa(".eco-card");
          cards.forEach((c, i) => {
            const next = cards[i + 1];
            if (!next) return;
            gsap.to(c, {
              scale: 0.92, "--dim": 0.35, ease: "none",
              scrollTrigger: { trigger: next, start: "top bottom", end: "top 30%", scrub: true },
            });
          });
        }));
      });

      /* 6. Photo wall drifts in two directions */
      mm.add("(min-width: 48rem) and (prefers-reduced-motion: no-preference)", (mctx) => {
        idle.add(() => mctx.add(() => {
          const sec = q(".eco-wall")!;
          sec.classList.add("is-drift");
          const tiles = qa(".eco-tile");
          const rowWidth = (odd: boolean) =>
            tiles.filter((_, i) => (i % 2 === 0) === odd).reduce((w, t) => w + t.getBoundingClientRect().width + 16, 0);
          const range = () => Math.max(0, Math.min(320, (Math.min(rowWidth(true), rowWidth(false)) - window.innerWidth) / 2));
          gsap.fromTo(sec, { "--shift": () => -range() }, {
            "--shift": () => range(), ease: "none",
            scrollTrigger: { trigger: sec, start: "top bottom", end: "bottom top", scrub: 0.5, invalidateOnRefresh: true },
          });
        }));
        return () => {
          q(".eco-wall")?.classList.remove("is-drift");
          gsap.set(q(".eco-wall"), { clearProps: "--shift" });
        };
      });

      /* 7. Finale: the wordmark rises and stretches as the page ends */
      mm.add("(prefers-reduced-motion: no-preference)", (mctx) => {
        idle.add(() => mctx.add(() => {
          gsap.fromTo(q(".eco-wordmark"), { yPercent: 45, scaleY: 0.6 }, {
            yPercent: 0, scaleY: 1, ease: "none", transformOrigin: "50% 100%",
            scrollTrigger: { trigger: q(".eco-wordmark"), start: "top bottom", end: "max", scrub: 0.4 },
          });
          gsap.fromTo(q(".eco-finale__photo"), { rotation: -12, scale: 0.8 }, {
            rotation: 0, scale: 1, ease: "none",
            scrollTrigger: { trigger: q(".eco-finale__card"), start: "top bottom", end: "center center", scrub: 0.4 },
          });
        }));
      });
    }, el);

    return () => {
      clearTimeout(introDone);
      document.documentElement.classList.remove("intro");
      idle.cancel();
      mm.revert();
      ctx.revert();
    };
  }, []);

  return (
    <div className="eco" ref={root}>
      <div className="eco-intro" aria-hidden="true">
        <div className="eco-intro__ring" />
        <LogoMark className="eco-intro__logo" variant="light" />
      </div>

      <a className="eco-skip" href="#main">Skip to content</a>
      <div className="eco-progress" aria-hidden="true" />

      {/* Header */}
      <header className="eco-nav" data-scrolled={scrolled}>
        <div className="eco-nav__bar">
          <button type="button" className="eco-brand" onClick={() => go("top")} aria-label="EcoAlly, back to top">
            <LogoMark />
            <span>Eco<span className="eco-brand__ally">Ally</span></span>
          </button>
          <nav className="eco-nav__links" aria-label="Page sections">
            <RollLink label="Features" onClick={() => go("features")} />
            <RollLink label="How it works" onClick={() => go("how-it-works")} />
            <RollLink label="For teachers" onClick={() => go("for-teachers")} />
          </nav>
          <div className="eco-nav__actions">
            <RollLink label="Sign in" onClick={leave(onLogin)} />
            <button type="button" className="eco-btn eco-btn--sm" onClick={leave(onGetStarted)}>Create account</button>
          </div>
          <button type="button" className="eco-menu-btn" onClick={openMenu} aria-label="Open menu" aria-haspopup="dialog">
            <Menu size={20} />
          </button>
        </div>
      </header>

      <dialog className="eco-menu" ref={menuRef} aria-label="Menu">
        <div className="eco-menu__inner">
          <div className="eco-menu__top">
            <span className="eco-brand eco-brand--light"><LogoMark variant="light" /><span>Eco<span className="eco-brand__ally">Ally</span></span></span>
            <button type="button" className="eco-menu__close" onClick={() => menuRef.current?.close()} aria-label="Close menu">
              <X size={20} />
            </button>
          </div>
          <nav aria-label="Page sections">
            <button type="button" onClick={() => go("features")}>Features</button>
            <button type="button" onClick={() => go("how-it-works")}>How it works</button>
            <button type="button" onClick={() => go("for-teachers")}>For teachers</button>
          </nav>
          <div className="eco-menu__cta">
            <button type="button" className="eco-btn" onClick={leave(onGetStarted)}>Create account</button>
            <button type="button" className="eco-btn eco-btn--ghost eco-btn--light" onClick={leave(onLogin)}>Sign in</button>
          </div>
        </div>
      </dialog>

      <main id="main">
        {/* 1. Hero */}
        <section className="eco-hero" id="top" aria-labelledby="hero-title">
          <div className="eco-hero__stage">
            <div className="eco-hero__copy">
              <h1 id="hero-title" className="eco-rise" style={{ ["--i" as any]: 0 }}>
                Learn about the planet by looking after it.
              </h1>
              <p className="eco-lede eco-rise" style={{ ["--i" as any]: 1 }}>
                EcoAlly is a learning platform for schools. Students take quizzes, do real eco challenges outdoors,
                upload photo proof and earn points. Teachers see the whole class at a glance.
              </p>
              <div className="eco-hero__actions eco-rise" style={{ ["--i" as any]: 2 }}>
                <button type="button" className="eco-btn" onClick={leave(onGetStarted)}>Start learning</button>
                <button type="button" className="eco-btn eco-btn--ghost" onClick={() => go("features")}>See what it does</button>
              </div>
              <ul className="eco-hero__facts eco-rise" style={{ ["--i" as any]: 3 }} aria-label="What students get">
                <li>Eco-points</li>
                <li>Badges</li>
                <li>Daily streaks</li>
                <li>Class leaderboard</li>
              </ul>
            </div>

            <figure className="eco-hero__frame eco-rise" style={{ ["--i" as any]: 2 }}>
              <Photo k="seedling" sizes="(min-width: 60rem) 45vw, 92vw" eager />
              <figcaption className="eco-hero__tag"><b aria-hidden="true">+</b>Challenge approved: 50 points</figcaption>
            </figure>

            <p className="eco-hero__word" aria-hidden="true">EcoAlly</p>

            <div className="eco-hero__after" aria-hidden="true">
              <p>Small actions add up when the whole class does them.</p>
            </div>
          </div>
        </section>

        {/* 2. Statement */}
        <section className="eco-statement" aria-label="What EcoAlly does">
          <figure className="eco-float eco-float--a" data-speed="1.4"><Photo k="kids-seedling" sizes="14rem" /></figure>
          <figure className="eco-float eco-float--b" data-speed="0.7"><Photo k="monarch" sizes="10rem" /></figure>
          <figure className="eco-float eco-float--c" data-speed="1.1"><Photo k="beach" sizes="15rem" /></figure>
          <figure className="eco-float eco-float--d" data-speed="1.8"><Photo k="bee" sizes="9rem" /></figure>
          <div className="eco-wrap">
            <p className="eco-statement__text">
              Every quiz answered, every seedling planted and every bag of litter picked up turns into
              <em> points, badges and a place on the class board.</em> EcoAlly turns what students learn into
              things they do.
            </p>
          </div>
        </section>

        {/* 3. Features stage */}
        <section className="eco-features" id="features" aria-labelledby="features-title">
          <div className="eco-features__head">
            <div className="eco-wrap">
              <h2 id="features-title" className="eco-display">Five ways to learn, one place to count it.</h2>
              <p className="eco-lede">Everything a student does in EcoAlly earns progress you can see.</p>
            </div>
          </div>
          <div className="eco-features__track">
            <div className="eco-features__stage">
              {FEATURES.map((f) => (
                <article className="eco-feature" data-tone={f.tone} key={f.name}>
                  <div className="eco-feature__text">
                    <h3 className="eco-feature__name">{f.name}</h3>
                    <p className="eco-feature__desc">{f.desc}</p>
                    <ul className="eco-feature__list">
                      {f.tags.map((t) => <li key={t}>{t}</li>)}
                    </ul>
                  </div>
                  <figure className="eco-feature__photo">
                    <Photo k={f.photo} sizes="(min-width: 48rem) 45vw, 92vw" />
                  </figure>
                </article>
              ))}
              <div className="eco-features__dots" aria-hidden="true">
                {FEATURES.map((f) => <span key={f.name} />)}
              </div>
            </div>
          </div>
        </section>

        {/* 4. Steps */}
        <section className="eco-steps" id="how-it-works" aria-labelledby="steps-title">
          <div className="eco-wrap eco-steps__grid">
            <div className="eco-steps__aside">
              <h2 id="steps-title" className="eco-display">From sign-up to the school yard.</h2>
              <figure className="eco-steps__photo">
                <Photo k="planting" sizes="(min-width: 60rem) 40vw, 92vw" />
              </figure>
            </div>
            <div className="eco-steps__list">
            <div className="eco-steps__rail" aria-hidden="true"><span /></div>
            <ol>
              {STEPS.map((s, i) => (
                <li className="eco-step" key={s.title}>
                  <span className="eco-step__dot" aria-hidden="true">{i + 1}</span>
                  <div>
                    <h3>{s.title}</h3>
                    <p>{s.text}</p>
                  </div>
                </li>
              ))}
            </ol>
            </div>
          </div>
        </section>

        {/* 5. Teachers */}
        <section className="eco-teach" id="for-teachers" aria-labelledby="teach-title">
          <div className="eco-wrap eco-teach__grid">
            <div className="eco-teach__aside">
              <h2 id="teach-title" className="eco-display">Built for the teacher at the front of the room.</h2>
              <p className="eco-lede">
                Set the work, check the proof and see who needs a nudge, all from one dashboard.
              </p>
              <div className="eco-teach__actions">
                <button type="button" className="eco-btn" onClick={leave(onGetStarted)}>Join as a teacher</button>
                <button type="button" className="eco-btn eco-btn--ghost eco-btn--light" onClick={leave(onLogin)}>Sign in</button>
              </div>
            </div>

            <ul className="eco-cards">
              <li className="eco-card" style={{ ["--i" as any]: 0 }}>
                <h3>Create quizzes and challenges</h3>
                <p>Write your own questions, assign challenges to a class and share learning materials.</p>
                <div className="eco-mock" aria-hidden="true">
                  <strong>Which bin does a clean glass jar go in?</strong>
                  <div className="eco-mock__opt">General waste</div>
                  <div className="eco-mock__opt is-right">Glass recycling</div>
                  <div className="eco-mock__opt">Compost</div>
                </div>
              </li>
              <li className="eco-card" style={{ ["--i" as any]: 1 }}>
                <h3>Review photo proof</h3>
                <p>Students upload a photo for each challenge. Approve it and the points are added straight away.</p>
                <div className="eco-mock" aria-hidden="true">
                  {(["litter", "kids-dig", "beach"] as PhotoKey[]).map((k, i) => (
                    <div className="eco-mock__row" key={k}>
                      <img className="eco-mock__thumb" src={src(k, 800)} alt="" loading="lazy" width={52} height={52} />
                      <span style={{ flex: 1 }}>{["Street clean-up", "Plant a tree", "Beach clean-up"][i]}</span>
                      <span className={`eco-mock__pill ${i ? "eco-mock__pill--ok" : ""}`}>{i ? "Approved" : "To review"}</span>
                    </div>
                  ))}
                </div>
              </li>
              <li className="eco-card" style={{ ["--i" as any]: 2 }}>
                <h3>Track every student</h3>
                <p>See module completion, points and streaks for each student, and download reports for the class.</p>
                <div className="eco-mock" aria-hidden="true">
                  {[["Waste and recycling", 82], ["Water", 64], ["Wildlife", 47]].map(([t, v]) => (
                    <div className="eco-mock__row" key={t as string}>
                      <span style={{ width: "9.5rem" }}>{t}</span>
                      <span className="eco-mock__bar"><span style={{ width: `${v}%` }} /></span>
                    </div>
                  ))}
                </div>
              </li>
              <li className="eco-card" style={{ ["--i" as any]: 3 }}>
                <h3>Run the class leaderboard</h3>
                <p>A little friendly competition keeps the class coming back for the next challenge.</p>
                <div className="eco-mock" aria-hidden="true">
                  {["Team Fern", "Team River", "Team Sun"].map((t, i) => (
                    <div className="eco-mock__row" key={t}>
                      <span><strong>{i + 1}</strong>&nbsp;&nbsp;{t}</span>
                      <span className="eco-mock__pill">{["1st", "2nd", "3rd"][i]}</span>
                    </div>
                  ))}
                </div>
              </li>
            </ul>
          </div>
        </section>

        {/* 6. Photo wall */}
        <section className="eco-wall" aria-labelledby="wall-title">
          <div className="eco-wrap">
            <h2 id="wall-title" className="eco-display">The best lessons happen outside.</h2>
          </div>
          <ul className="eco-wall__list">
            {WALL.map((t, i) => (
              <React.Fragment key={t.k}>
                {i === WALL.length / 2 && <li className="eco-wall__break" aria-hidden="true" />}
                <li className="eco-tile" data-shape={t.shape}>
                  <figure>
                    <Photo k={t.k} sizes="24rem" />
                    <figcaption>{t.cap}</figcaption>
                  </figure>
                </li>
              </React.Fragment>
            ))}
          </ul>
        </section>

        {/* 7. Finale */}
        <section className="eco-finale" aria-labelledby="finale-title">
          <div className="eco-wrap">
            <div className="eco-finale__card">
              <h2 id="finale-title" className="eco-display">Bring EcoAlly to your class.</h2>
              <p className="eco-lede">Create a free account as a student, a teacher or a school admin and start with your first quiz today.</p>
              <div className="eco-finale__actions">
                <button type="button" className="eco-btn eco-btn--dark" onClick={leave(onGetStarted)}>Create account</button>
                <button type="button" className="eco-btn eco-btn--ghost" onClick={leave(onLogin)}>Sign in</button>
              </div>
              <figure className="eco-finale__photo"><Photo k="sunforest" sizes="26rem" /></figure>
            </div>
          </div>
          <svg className="eco-wordmark" viewBox="0 0 1000 250" aria-hidden="true" focusable="false">
            <text x="8" y="196" textLength="960" lengthAdjust="spacingAndGlyphs" fontSize="250" fill="currentColor">EcoAlly</text>
          </svg>
        </section>
      </main>

      <footer className="eco-foot">
        <div className="eco-wrap">
          <div className="eco-foot__grid">
            <div>
              <span className="eco-brand eco-brand--light"><LogoMark variant="light" /><span>Eco<span className="eco-brand__ally">Ally</span></span></span>
              <p style={{ marginTop: "1rem", maxWidth: "22rem", lineHeight: 1.55 }}>
                Environmental learning for schools: quizzes, real-world challenges and rewards, with a dashboard for teachers.
              </p>
            </div>
            <div>
              <h3>Explore</h3>
              <ul>
                <li><button type="button" className="eco-link" onClick={() => go("features")}>Features</button></li>
                <li><button type="button" className="eco-link" onClick={() => go("how-it-works")}>How it works</button></li>
                <li><button type="button" className="eco-link" onClick={() => go("for-teachers")}>For teachers</button></li>
              </ul>
            </div>
            <div>
              <h3>Account</h3>
              <ul>
                <li><button type="button" className="eco-link" onClick={leave(onGetStarted)}>Create account</button></li>
                <li><button type="button" className="eco-link" onClick={leave(onLogin)}>Sign in</button></li>
              </ul>
            </div>
            <div>
              <h3>About</h3>
              <ul>
                <li><button type="button" className="eco-link" onClick={() => openDialog(creditsRef.current)}>Photo credits</button></li>
                <li><a href="https://github.com/kalyanram003/EcoAlly" target="_blank" rel="noreferrer">Source code on GitHub</a></li>
              </ul>
            </div>
          </div>
          <p className="eco-foot__bottom">© {new Date().getFullYear()} EcoAlly.</p>
        </div>
      </footer>

      {/* Phone action bar */}
      <div className="eco-bar" data-hidden={barHidden}>
        <button type="button" className="eco-btn" onClick={leave(onGetStarted)}>Start learning</button>
        <button type="button" className="eco-btn eco-btn--ghost eco-btn--light" onClick={leave(onLogin)}>Sign in</button>
      </div>


      <dialog className="eco-dialog" ref={creditsRef} aria-labelledby="credits-title">
        <button type="button" className="eco-dialog__close" onClick={() => creditsRef.current?.close()} aria-label="Close photo credits">
          <X size={20} />
        </button>
        <div className="eco-credits">
          <h2 id="credits-title">Photo credits</h2>
          <p>All photos come from Wikimedia Commons and are used under the licence shown. They have been resized and converted to WebP.</p>
          <ul>
            {CREDIT_ORDER.map((k) => {
              const p = photos[k];
              return (
                <li key={k}>
                  <img src={src(k, 800)} alt="" loading="lazy" width={56} height={56} />
                  <span>
                    {p.title.replace(/\.(jpe?g|png)$/i, "")} by {p.author || "unknown author"},{" "}
                    {LICENCE_URL[p.license] ? (
                      <a href={LICENCE_URL[p.license]} target="_blank" rel="noreferrer license">{p.license}</a>
                    ) : (
                      p.license
                    )}
                    .{" "}
                    <a href={p.source} target="_blank" rel="noreferrer">Source</a>
                  </span>
                </li>
              );
            })}
          </ul>
        </div>
      </dialog>
    </div>
  );
};
