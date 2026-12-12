import React from "react";
import { motion } from "framer-motion";
import { Home, Brain, Target, Trophy, User, Map, LogOut, Coins, Flame, AlertTriangle } from "lucide-react";

interface SidebarNavProps {
    activeTab: string;
    setActiveTab: (tab: string) => void;
    userPoints: number;
    currentStreak: number;
    onLogout: () => void;
    currentUser: any;
}

export const SidebarNav: React.FC<SidebarNavProps> = ({
    activeTab,
    setActiveTab,
    userPoints,
    currentStreak,
    onLogout,
    currentUser,
}) => {
    const getInitial = () => {
        if (currentUser?.firstName) return currentUser.firstName.charAt(0).toUpperCase();
        if (currentUser?.username) return currentUser.username.charAt(0).toUpperCase();
        return "U";
    };

    const displayName = currentUser?.firstName
        ? `${currentUser.firstName} ${currentUser.lastName ?? ""}`.trim()
        : (currentUser?.username ?? "Student");

    const navItems = [
        { id: "home", label: "Home", icon: Home },
        { id: "quiz", label: "Quizzes", icon: Brain },
        { id: "challenges", label: "Challenges", icon: Target },
        { id: "ecomap", label: "Eco Map", icon: Map },
        { id: "awakemap", label: "Awake Map", icon: AlertTriangle },
        { id: "ranking", label: "Leaderboard", icon: Trophy },
        { id: "profile", label: "Profile", icon: User },
    ];

    return (
        <aside
            className="hidden lg:flex flex-col h-[calc(100vh-var(--header-height))] sticky bg-[var(--canopy)] text-white overflow-y-auto sidebar-scroll shrink-0"
            style={{ width: "var(--sidebar-width)", top: "var(--header-height)" }}
        >
            <div className="m-3 p-4 bg-white/[0.06] ring-1 ring-white/10" style={{ borderRadius: "var(--leaf)" }}>
                <div className="flex items-center gap-3">
                    <div className="w-12 h-12 shrink-0 rounded-full bg-[var(--sun)] text-[var(--ink)] grid place-items-center text-xl font-bold">
                        {getInitial()}
                    </div>
                    <div className="min-w-0">
                        <div className="font-semibold leading-tight truncate">{displayName}</div>
                        <div className="text-xs text-white/70 mt-0.5">Student</div>
                    </div>
                </div>
                <div className="grid grid-cols-2 gap-2 mt-4">
                    <div className="rounded-xl bg-white/[0.07] px-3 py-2">
                        <div className="flex items-center gap-1.5 text-[var(--sun)] text-xs font-semibold"><Coins className="w-3.5 h-3.5" />Points</div>
                        <div className="text-lg font-bold mt-0.5">{userPoints.toLocaleString()}</div>
                    </div>
                    <div className="rounded-xl bg-white/[0.07] px-3 py-2">
                        <div className="flex items-center gap-1.5 text-[#f09b6f] text-xs font-semibold"><Flame className="w-3.5 h-3.5" />Streak</div>
                        <div className="text-lg font-bold mt-0.5">{currentStreak} d</div>
                    </div>
                </div>
            </div>

            <nav className="flex-1 px-3 py-2 space-y-1" aria-label="Main">
                {navItems.map((item) => {
                    const active = activeTab === item.id;
                    return (
                        <button
                            key={item.id}
                            type="button"
                            onClick={() => setActiveTab(item.id)}
                            aria-current={active ? "page" : undefined}
                            className={`relative w-full flex items-center gap-3 py-2.5 px-3.5 rounded-full text-[0.95rem] font-medium transition-colors ${active ? "text-[var(--ink)]" : "text-white/80 hover:text-white hover:bg-white/[0.06]"}`}
                        >
                            {active && (
                                <motion.span
                                    layoutId="sidebar-pill"
                                    className="absolute inset-0 rounded-full bg-[var(--sun)]"
                                    transition={{ type: "spring", stiffness: 420, damping: 36 }}
                                />
                            )}
                            <item.icon className="relative w-5 h-5" />
                            <span className="relative">{item.label}</span>
                        </button>
                    );
                })}
            </nav>

            <div className="p-4 mt-auto border-t border-white/10">
                <button
                    type="button"
                    onClick={onLogout}
                    className="flex items-center w-full gap-2 text-white/70 hover:text-[var(--sun)] text-sm font-medium transition-colors min-h-11"
                >
                    <LogOut className="w-4 h-4" />
                    <span>Log out</span>
                </button>
            </div>
        </aside>
    );
};
