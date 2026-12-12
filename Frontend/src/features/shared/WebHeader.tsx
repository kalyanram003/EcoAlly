import React, { useState } from "react";
import { Flame, Coins, Bell, Menu, X } from "lucide-react";
import { AnimatePresence, motion } from "framer-motion";
import { LeafMark } from "../auth/AuthAside";

interface WebHeaderProps {
    activeTab: string;
    setActiveTab: (tab: string) => void;
    userPoints: number;
    currentStreak: number;
    onLogout: () => void;
    currentUser: any;
}

const TITLES: Record<string, string> = {
    home: "Home",
    quiz: "Quizzes",
    challenges: "Challenges",
    materials: "Learning materials",
    ecomap: "Eco Map",
    awakemap: "Awake Map",
    ranking: "Leaderboard",
    profile: "Profile",
};

export const WebHeader: React.FC<WebHeaderProps> = ({
    activeTab,
    setActiveTab,
    userPoints,
    currentStreak,
    currentUser,
}) => {
    const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

    const getInitial = () => {
        if (currentUser?.firstName) return currentUser.firstName.charAt(0).toUpperCase();
        if (currentUser?.username) return currentUser.username.charAt(0).toUpperCase();
        return "U";
    };

    const navLinks = [
        { id: "home", label: "Home" },
        { id: "quiz", label: "Quizzes" },
        { id: "challenges", label: "Challenges" },
        { id: "ecomap", label: "Eco Map" },
        { id: "awakemap", label: "Awake Map" },
        { id: "ranking", label: "Leaderboard" },
        { id: "profile", label: "Profile" },
    ];

    return (
        <>
            <header
                className="sticky top-0 z-40 bg-[var(--paper)]/85 backdrop-blur-md border-b border-[var(--border-light)]"
                style={{ height: "var(--header-height)" }}
            >
                <div className="px-4 sm:px-6 lg:px-8 h-full flex items-center justify-between gap-4">
                    <button
                        type="button"
                        className="flex items-center gap-2.5 rounded-full pr-2"
                        onClick={() => setActiveTab("home")}
                        aria-label="EcoAlly home"
                    >
                        <LeafMark className="w-9 h-9" />
                        <span className="text-xl text-gray-900" style={{ fontFamily: "var(--font-display)" }}>EcoAlly</span>
                    </button>

                    <AnimatePresence mode="wait">
                        <motion.h1
                            key={activeTab}
                            initial={{ y: 14, opacity: 0 }}
                            animate={{ y: 0, opacity: 1 }}
                            exit={{ y: -14, opacity: 0 }}
                            transition={{ duration: 0.25, ease: [0.16, 1, 0.3, 1] }}
                            className="hidden lg:block flex-1 text-2xl text-gray-900 ml-[calc(var(--sidebar-width)-11rem)]"
                            style={{ fontFamily: "var(--font-display)" }}
                        >
                            {TITLES[activeTab] ?? ""}
                        </motion.h1>
                    </AnimatePresence>

                    <div className="flex items-center gap-2 sm:gap-3">
                        <div className="hidden sm:flex items-center gap-1.5 bg-[var(--monarch)]/12 text-[#9c3f1a] rounded-full px-3 py-1.5 text-sm font-semibold" title="Day streak">
                            <Flame className="w-4 h-4" />
                            <span>{currentStreak}</span>
                        </div>
                        <div className="hidden sm:flex items-center gap-1.5 bg-[var(--sun)] text-[var(--ink)] rounded-full px-3 py-1.5 text-sm font-semibold" title="Eco-points">
                            <Coins className="w-4 h-4" />
                            <span>{userPoints.toLocaleString()}</span>
                        </div>
                        <button type="button" className="w-10 h-10 grid place-items-center rounded-full text-gray-500 hover:text-gray-900 hover:bg-gray-100 transition-colors" aria-label="Notifications">
                            <Bell className="w-5 h-5" />
                        </button>
                        <button
                            type="button"
                            onClick={() => setActiveTab("profile")}
                            className="w-10 h-10 rounded-full bg-[var(--canopy)] text-[var(--sun)] grid place-items-center text-base font-bold hover:ring-2 hover:ring-[var(--fern)] hover:ring-offset-2 transition-all"
                            aria-label="Open your profile"
                        >
                            {getInitial()}
                        </button>
                        <button
                            type="button"
                            className="flex lg:hidden w-10 h-10 items-center justify-center rounded-full bg-[var(--canopy)] text-white"
                            onClick={() => setMobileMenuOpen((prev) => !prev)}
                            aria-label={mobileMenuOpen ? "Close menu" : "Open menu"}
                            aria-expanded={mobileMenuOpen}
                        >
                            {mobileMenuOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
                        </button>
                    </div>
                </div>
            </header>

            <AnimatePresence>
                {mobileMenuOpen && (
                    <motion.nav
                        initial={{ clipPath: "circle(0% at 95% 0%)" }}
                        animate={{ clipPath: "circle(150% at 95% 0%)" }}
                        exit={{ clipPath: "circle(0% at 95% 0%)" }}
                        transition={{ duration: 0.45, ease: [0.16, 1, 0.3, 1] }}
                        className="block lg:hidden fixed left-0 right-0 bottom-0 bg-[var(--canopy)] z-30 px-5 py-6 overflow-y-auto"
                        style={{ top: "var(--header-height)" }}
                        aria-label="Main"
                    >
                        {navLinks.map((link, i) => (
                            <motion.button
                                key={link.id}
                                type="button"
                                initial={{ y: 24, opacity: 0 }}
                                animate={{ y: 0, opacity: 1 }}
                                transition={{ delay: 0.05 + i * 0.03 }}
                                onClick={() => { setActiveTab(link.id); setMobileMenuOpen(false); }}
                                className={`block w-full text-left py-3 text-4xl border-b border-white/10 ${activeTab === link.id ? "text-[var(--sun)]" : "text-white"}`}
                                style={{ fontFamily: "var(--font-display)" }}
                            >
                                {link.label}
                            </motion.button>
                        ))}
                    </motion.nav>
                )}
            </AnimatePresence>
        </>
    );
};
