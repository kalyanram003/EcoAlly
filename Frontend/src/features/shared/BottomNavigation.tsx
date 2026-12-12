import { motion } from "framer-motion";
import { Home, Brain, Target, Trophy, User, Map, AlertTriangle } from "lucide-react";

interface BottomNavigationProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
}

export function BottomNavigation({ activeTab, setActiveTab }: BottomNavigationProps) {
  const tabs = [
    { id: "home", label: "Home", icon: Home },
    { id: "quiz", label: "Quiz", icon: Brain },
    { id: "challenges", label: "Tasks", icon: Target },
    { id: "ecomap", label: "Map", icon: Map },
    { id: "awakemap", label: "Report", icon: AlertTriangle },
    { id: "ranking", label: "Ranks", icon: Trophy },
    { id: "profile", label: "Me", icon: User },
  ];

  return (
    <nav
      aria-label="Main"
      className="mx-2 mb-2 sm:mx-4 sm:mb-3 bg-[var(--canopy)] rounded-[1.6rem] px-1.5 py-1.5 flex justify-around items-center shadow-[0_16px_40px_-12px_rgba(0,0,0,.5)]"
      style={{ paddingBottom: "max(0.375rem, env(safe-area-inset-bottom))" }}
    >
      {tabs.map((tab) => {
        const Icon = tab.icon;
        const isActive = activeTab === tab.id;
        return (
          <button
            key={tab.id}
            type="button"
            onClick={() => setActiveTab(tab.id)}
            aria-current={isActive ? "page" : undefined}
            className={`relative flex flex-col items-center gap-0.5 py-2 rounded-2xl transition-colors flex-1 min-w-0 min-h-[3.1rem] ${isActive ? "text-[var(--ink)]" : "text-white/75"}`}
          >
            {isActive && (
              <motion.span
                layoutId="bottom-pill"
                className="absolute inset-0 rounded-2xl bg-[var(--sun)]"
                transition={{ type: "spring", stiffness: 420, damping: 36 }}
              />
            )}
            <Icon className="relative w-5 h-5" />
            <span className="relative text-[12px] font-semibold truncate w-full text-center">{tab.label}</span>
          </button>
        );
      })}
    </nav>
  );
}
