import { useState } from "react";
import { User, GraduationCap } from "lucide-react";
import { AuthAside, AuthBrand } from "./AuthAside";
import { src } from "../landing/photos";
import { Button } from "../../components/ui/button";

interface RoleSelectorProps {
  onRoleSelect: (role: "student" | "teacher") => void;
}

export function RoleSelector({ onRoleSelect }: RoleSelectorProps) {
  const [selectedRole, setSelectedRole] = useState<"student" | "teacher" | null>(null);

  const roles = [
    {
      id: "student" as const,
      title: "Student",
      description: "I'm here to learn and grow",
      icon: User,
      color: "bg-[var(--river)]",
      hoverColor: "hover:bg-blue-600"
    },
    {
      id: "teacher" as const,
      title: "Teacher",
      description: "I want to guide and educate",
      icon: GraduationCap,
      color: "bg-[var(--fern)]",
      hoverColor: "hover:bg-purple-600"
    }
  ];

  const handleContinue = () => {
    if (selectedRole) {
      onRoleSelect(selectedRole);
    }
  };

  const pics = { student: "kids-dig", teacher: "school-plant" } as const;

  return (
    <div className="min-h-screen flex bg-[var(--bg-base)]">
      <AuthAside
        title="Who is signing in today?"
        text="Students and teachers each get their own space. Pick yours to continue."
        photo="fieldtrip"
        alt="Students on a field trip walking by a river"
      />

      <div className="flex-1 flex flex-col items-center justify-center px-5 py-10 sm:px-10">
        <AuthBrand />
        <div className="w-full max-w-2xl">
          <div className="mb-10">
            <h1 className="text-4xl sm:text-5xl leading-[0.95] mb-3" style={{ fontFamily: "var(--font-display)" }}>
              How do you want to join?
            </h1>
            <p className="text-gray-600 text-lg">Choose your role to get the right dashboard.</p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5 mb-8" role="radiogroup" aria-label="Role">
            {roles.map((role) => {
              const Icon = role.icon;
              const isSelected = selectedRole === role.id;
              const k = pics[role.id];
              return (
                <button
                  key={role.id}
                  type="button"
                  role="radio"
                  aria-checked={isSelected}
                  onClick={() => setSelectedRole(role.id)}
                  onDoubleClick={() => onRoleSelect(role.id)}
                  className={`group text-left overflow-hidden bg-white transition-all duration-300 ring-2 ${
                    isSelected
                      ? "ring-[var(--fern)] shadow-[var(--shadow-lg)] -translate-y-1"
                      : "ring-transparent shadow-[var(--shadow-sm)] hover:shadow-[var(--shadow-md)] hover:-translate-y-0.5"
                  }`}
                  style={{ borderRadius: "var(--leaf)" }}
                >
                  <div className="relative aspect-[16/10] overflow-hidden bg-[var(--sage-100)]">
                    <img
                      src={src(k, 800)}
                      alt=""
                      width={800}
                      height={500}
                      className="w-full h-full object-cover transition-transform duration-700 group-hover:scale-105"
                    />
                    <span className={`absolute top-3 right-3 w-7 h-7 rounded-full grid place-items-center transition-colors ${isSelected ? "bg-[var(--sun)]" : "bg-white/85"}`}>
                      {isSelected && <span className="w-2.5 h-2.5 rounded-full bg-[var(--canopy)]" />}
                    </span>
                  </div>
                  <div className="p-5 flex items-center gap-4">
                    <div className={`w-12 h-12 shrink-0 rounded-xl grid place-items-center ${role.color}`}>
                      <Icon className="w-6 h-6 text-white" />
                    </div>
                    <div>
                      <h3 className="text-xl text-gray-900" style={{ fontFamily: "var(--font-display)" }}>{role.title}</h3>
                      <p className="text-sm text-gray-600 mt-0.5">{role.description}</p>
                    </div>
                  </div>
                </button>
              );
            })}
          </div>

          <Button
            onClick={handleContinue}
            disabled={!selectedRole}
            className="w-full h-14 rounded-full bg-[var(--sun)] hover:bg-[var(--sun-2)] text-[var(--ink)] text-base font-semibold transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {selectedRole ? `Continue as ${roles.find((r) => r.id === selectedRole)?.title.toLowerCase()}` : "Choose a role to continue"}
          </Button>
        </div>
      </div>
    </div>
  );
}
