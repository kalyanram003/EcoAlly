import { motion } from "framer-motion";
import React from "react";
import { Users, BarChart3, Trophy, FileText, Settings, LogOut, ClipboardCheck, Brain } from "lucide-react";

interface TeacherSidebarProps {
    activeSection: string;
    setActiveSection: (section: "overview" | "classes" | "students" | "challenges" | "reports" | "settings" | "reviews" | "quizzes") => void;
    currentUser?: any;
    onLogout?: () => void;
}

export const TeacherSidebar: React.FC<TeacherSidebarProps> = ({
    activeSection,
    setActiveSection,
    currentUser,
    onLogout,
}) => {
    const menuItems = [
        { id: "overview", label: "Overview", icon: BarChart3 },
        { id: "classes", label: "Classes", icon: Users },
        { id: "students", label: "Students", icon: Users },
        { id: "challenges", label: "Challenges", icon: Trophy },
        { id: "quizzes", label: "Quizzes", icon: Brain },
        { id: "reports", label: "Reports", icon: FileText },
        { id: "reviews", label: "📋 Reviews", icon: ClipboardCheck },
        { id: "settings", label: "Settings", icon: Settings }
    ];

    return (
        <aside
            className="hidden lg:flex flex-col h-[calc(100vh-var(--header-height))] sticky bg-[var(--canopy)] text-white overflow-y-auto sidebar-scroll shrink-0"
            style={{ width: 'var(--sidebar-width)', top: 'var(--header-height)' }}
        >
            <nav className="flex-1 px-3 py-5 space-y-1" aria-label="Teacher dashboard">
                <div className="text-sm font-semibold text-white/60 mb-3 px-3.5">Dashboard</div>
                {menuItems.map((item) => {
                    const active = activeSection === item.id;
                    return (
                        <button
                            key={item.id}
                            type="button"
                            onClick={() => setActiveSection(item.id as any)}
                            aria-current={active ? "page" : undefined}
                            className={`relative w-full flex items-center gap-3 px-3.5 py-2.5 rounded-full text-[0.95rem] font-medium transition-colors ${active ? "text-[var(--ink)]" : "text-white/80 hover:text-white hover:bg-white/[0.06]"}`}
                        >
                            {active && (
                                <motion.span
                                    layoutId="teacher-pill"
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
                <div className="flex items-center gap-3 bg-white/[0.06] ring-1 ring-white/10 p-3 mb-3" style={{ borderRadius: 'var(--leaf)' }}>
                    <div className="w-10 h-10 rounded-full bg-[var(--sun)] text-[var(--ink)] flex items-center justify-center font-bold shrink-0">
                        {currentUser?.firstName?.charAt(0).toUpperCase() ?? currentUser?.username?.charAt(0).toUpperCase() ?? 'T'}
                    </div>
                    <div className="overflow-hidden">
                        <p className="text-sm font-semibold truncate">{currentUser?.firstName ? `${currentUser.firstName} ${currentUser.lastName ?? ''}`.trim() : 'Teacher account'}</p>
                        <p className="text-xs text-white/65 truncate">{currentUser?.userType === 'admin' ? 'School admin' : 'Teacher'}</p>
                    </div>
                </div>
                <button
                    type="button"
                    className="flex items-center w-full gap-2 text-white/70 hover:text-[var(--sun)] text-sm font-medium transition-colors min-h-11 px-1"
                    onClick={() => onLogout?.()}
                >
                    <LogOut className="w-4 h-4" />
                    <span>Log out</span>
                </button>
            </div>
        </aside>
    );
};
