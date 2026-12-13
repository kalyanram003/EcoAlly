import { useState, useEffect } from "react";
import { Plus, Send, Trophy, Users, Calendar, Clock, GamepadIcon, Heart, Brain, Recycle } from "lucide-react";
import { Card } from "../../components/ui/card";
import { Button } from "../../components/ui/button";
import * as api from "../../lib/api";

interface TeacherChallengeAssignmentProps {
  currentUser: any;
  selectedClass: string;
}

export function TeacherChallengeAssignment({ currentUser, selectedClass }: TeacherChallengeAssignmentProps) {
  const [showCreateChallenge, setShowCreateChallenge] = useState(false);
  const [selectedChallengeType, setSelectedChallengeType] = useState<string>("");
  const [editingChallenge, setEditingChallenge] = useState<any | null>(null);
  const [challengeForm, setChallengeForm] = useState({
    title: "",
    description: "",
    type: "",
    difficulty: "EASY",
    duration: "1",
    points: 50,
    deadline: "",
    aiVerifiesPlant: false
  });
  const [editForm, setEditForm] = useState<any>({});
  const [assignedChallenges, setAssignedChallenges] = useState<any[]>([]);
  const [loadingChallenges, setLoadingChallenges] = useState(true);
  const [isCreating, setIsCreating] = useState(false);
  const [isSavingEdit, setIsSavingEdit] = useState(false);
  const [isDeleting, setIsDeleting] = useState<number | null>(null);
  const [isTogglingPublish, setIsTogglingPublish] = useState<number | null>(null);

  const challengeTypes = [
    {
      id: "games",
      name: "Games & Puzzles",
      icon: GamepadIcon,
      color: "bg-purple-100 text-purple-600",
      description: "Interactive games, puzzles, and educational activities",
      subcategories: ["Memory Games", "Puzzle Games", "Word Games", "Math Games", "Science Simulations"]
    },
    {
      id: "social",
      name: "Social Challenges",
      icon: Heart,
      color: "bg-pink-100 text-pink-600",
      description: "Team-based activities and community engagement",
      subcategories: ["Group Projects", "Community Service", "Peer Collaboration", "Family Activities", "School Events"]
    },
    {
      id: "creative",
      name: "Creative Projects",
      icon: Brain,
      color: "bg-blue-100 text-blue-600",
      description: "Art, design, and creative expression activities",
      subcategories: ["Art Projects", "Photography", "Video Creation", "Writing", "Design Challenges"]
    },
    {
      id: "environmental",
      name: "Environmental Action",
      icon: Recycle,
      color: "bg-green-100 text-green-600",
      description: "Real-world environmental activities and conservation",
      subcategories: ["Recycling Tasks", "Energy Conservation", "Nature Observation", "Green Living", "Sustainability Projects"]
    }
  ];

  useEffect(() => {
    api.getTeacherChallenges()
      .then((data) => setAssignedChallenges(data))
      .catch(() => setAssignedChallenges([]))
      .finally(() => setLoadingChallenges(false));
  }, []);

  const predefinedChallenges = {
    games: [
      "Ecosystem Builder Game",
      "Climate Change Quiz",
      "Renewable Energy Puzzle",
      "Ocean Life Memory Match",
      "Green City Planning Game"
    ],
    social: [
      "Family Eco Challenge",
      "School Garden Project",
      "Neighborhood Recycling Drive",
      "Environmental Awareness Campaign",
      "Green Team Leadership"
    ],
    creative: [
      "Design an Eco-Friendly Product",
      "Create Environmental Poster",
      "Nature Photography Contest",
      "Write Green Story",
      "Make Recycled Art"
    ],
    environmental: [
      "7-Day Energy Saving Challenge",
      "Plastic-Free Week",
      "Plant a Garden",
      "Water Conservation Audit",
      "Carbon Footprint Tracker"
    ]
  };

  const handleCreateChallenge = async () => {
    if (!challengeForm.title || !challengeForm.type) {
      alert("Please fill in title and challenge type");
      return;
    }
    if (!challengeForm.description.trim()) {
      alert("Please provide a description for the challenge.");
      return;
    }

    const typeMap: Record<string, string> = {
      environmental: "PHOTO",
      social: "SOCIAL",
      creative: "ACTION",
      games: "GAME",
      learning: "LEARNING",
    };

    const iconMap: Record<string, string> = {
      environmental: "🌱",
      social: "🤝",
      creative: "🎨",
      games: "🎮",
      learning: "📚",
    };

    const colorMap: Record<string, string> = {
      environmental: "bg-green-100",
      social: "bg-pink-100",
      creative: "bg-blue-100",
      games: "bg-purple-100",
      learning: "bg-yellow-100",
    };

    setIsCreating(true);
    try {
      const newChallenge = await api.createChallenge({
        title: challengeForm.title,
        description: challengeForm.description,
        type: typeMap[challengeForm.type] ?? "ACTION",
        difficulty: challengeForm.difficulty,
        points: challengeForm.points,
        duration: `${challengeForm.duration} day${challengeForm.duration === "1" ? "" : "s"}`,
        requirements: [],
        tips: [],
        icon: iconMap[challengeForm.type] ?? "🌍",
        color: colorMap[challengeForm.type] ?? "bg-green-100",
        published: true,
        // EcoLens only auto-decides plant photos; any other photo challenge goes to teacher review
        expectedCategory: challengeForm.type === "environmental" && challengeForm.aiVerifiesPlant ? "plant" : undefined,
      });

      setAssignedChallenges((prev) => [newChallenge, ...prev]);
      setShowCreateChallenge(false);
      setChallengeForm({
        title: "",
        description: "",
        type: "",
        difficulty: "EASY",
        duration: "1",
        points: 50,
        deadline: "",
        aiVerifiesPlant: false
      });
      alert(`✅ Challenge "${newChallenge.title}" created and assigned to students!`);
    } catch (err: any) {
      alert(`Failed to create challenge: ${err.message}`);
    } finally {
      setIsCreating(false);
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Delete this challenge?')) return;
    setIsDeleting(id);
    try {
      await api.deleteChallenge(String(id));
      setAssignedChallenges(prev => prev.filter(c => c.id !== id));
    } catch (err: any) {
      alert(`Failed to delete: ${err.message}`);
    } finally {
      setIsDeleting(null);
    }
  };

  const handleTogglePublish = async (challenge: any) => {
    setIsTogglingPublish(challenge.id);
    try {
      const updated = await api.toggleChallengePublish(String(challenge.id), !challenge.isPublished);
      setAssignedChallenges(prev =>
        prev.map(c => c.id === challenge.id ? { ...c, isPublished: !challenge.isPublished, ...updated } : c)
      );
    } catch (err: any) {
      alert(`Failed to toggle publish: ${err.message}`);
    } finally {
      setIsTogglingPublish(null);
    }
  };

  const handleSaveEdit = async () => {
    if (!editingChallenge) return;
    setIsSavingEdit(true);
    try {
      const updated = await api.updateChallenge(String(editingChallenge.id), {
        title: editForm.title,
        description: editForm.description,
        difficulty: editForm.difficulty?.toUpperCase(),
        points: editForm.points,
        duration: editForm.duration,
      });
      setAssignedChallenges(prev =>
        prev.map(c => c.id === editingChallenge.id ? { ...c, ...updated } : c)
      );
      setEditingChallenge(null);
    } catch (err: any) {
      alert(`Failed to save: ${err.message}`);
    } finally {
      setIsSavingEdit(false);
    }
  };

  const getDifficultyColor = (difficulty: string) => {
    switch (difficulty) {
      case "easy": return "bg-green-100 text-green-600";
      case "medium": return "bg-yellow-100 text-yellow-600";
      case "hard": return "bg-red-100 text-red-600";
      default: return "bg-gray-100 text-gray-600";
    }
  };

  return (
    <div className="p-4 space-y-6">
      {/* Header */}
      <div className="flex flex-col space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold text-gray-900">Challenge Assignment</h2>
            <p className="text-sm text-gray-600">Create and assign challenges to your class</p>
          </div>
          <Button
            onClick={() => setShowCreateChallenge(true)}
            className="bg-[#2ECC71] hover:bg-[#27AE60] text-white"
          >
            <Plus className="w-4 h-4 mr-2" />
            Create Challenge
          </Button>
        </div>
      </div>

      {/* Challenge Types Overview */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        {challengeTypes.map((type) => {
          const Icon = type.icon;
          return (
            <Card key={type.id} className="p-4 hover:shadow-md transition-shadow">
              <div className="flex items-center space-x-3 mb-2">
                <div className={`w-10 h-10 rounded-lg flex items-center justify-center ${type.color}`}>
                  <Icon className="w-5 h-5" />
                </div>
                <div>
                  <h3 className="font-medium text-gray-900">{type.name}</h3>
                  <p className="text-xs text-gray-600">{type.description}</p>
                </div>
              </div>
              <div className="text-sm text-gray-600">
                {type.subcategories.slice(0, 2).join(", ")}
                {type.subcategories.length > 2 && `, +${type.subcategories.length - 2} more`}
              </div>
            </Card>
          );
        })}
      </div>

      {/* Active Challenges */}
      <div>
        <h3 className="font-medium text-gray-900 mb-3">Assigned Challenges</h3>
        <div className="space-y-3">
          {loadingChallenges ? (
            <div className="text-sm text-gray-500">Loading challenges...</div>
          ) : assignedChallenges.length === 0 ? (
            <div className="text-sm text-gray-500">No challenges assigned yet.</div>
          ) : assignedChallenges.map((challenge) => (
            <Card key={challenge.id} className="p-4">
              <div className="flex items-center justify-between mb-3">
                <div className="flex items-center space-x-3">
                  <div className="w-10 h-10 bg-[#2ECC71] rounded-lg flex items-center justify-center">
                    <Trophy className="w-5 h-5 text-white" />
                  </div>
                  <div>
                    <h4 className="font-medium text-gray-900">{challenge.title}</h4>
                    <p className="text-sm text-gray-600">
                      {challengeTypes.find(t => t.id === challenge.type)?.name ?? challenge.type}
                    </p>
                  </div>
                </div>
                <div className="flex items-center space-x-2">
                  <span
                    className={`px-2 py-1 rounded-full text-xs font-medium ${challenge.isPublished
                      ? "bg-green-100 text-green-700"
                      : "bg-gray-100 text-gray-600"
                      }`}
                  >
                    {challenge.isPublished ? "Published" : "Draft"}
                  </span>
                  <span className={`px-2 py-1 rounded-full text-xs font-medium ${getDifficultyColor(challenge.difficulty)}`}>
                    {challenge.difficulty.charAt(0).toUpperCase() + challenge.difficulty.slice(1)}
                  </span>
                </div>
              </div>

              {/* Progress Bar */}
              <div className="mb-3">
                <div className="flex items-center justify-between mb-1">
                  <span className="text-sm text-gray-600">Submissions</span>
                  <span className="text-sm text-gray-600">
                    {challenge.totalSubmissions ?? 0} submissions
                  </span>
                </div>
                <div className="w-full bg-gray-200 rounded-full h-2">
                  <div
                    className="bg-[#2ECC71] h-2 rounded-full transition-all duration-300"
                    style={{
                      width: `${(challenge.totalSubmissions ?? 0) > 0 ? 100 : 0}%`,
                    }}
                  />
                </div>
              </div>

              {/* Challenge Details */}
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 text-sm text-gray-600">
                <div className="flex items-center space-x-1">
                  <Clock className="w-4 h-4" />
                  <span>{challenge.duration}</span>
                </div>
                <div className="flex items-center space-x-1">
                  <Trophy className="w-4 h-4" />
                  <span>{challenge.points} points</span>
                </div>
                <div className="flex items-center space-x-1">
                  <Calendar className="w-4 h-4" />
                  <span>Due {challenge.deadline}</span>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="flex flex-wrap gap-2 mt-3 pt-3 border-t border-gray-100">
                <Button
                  variant="outline"
                  size="sm"
                  className="flex-1"
                  onClick={() => {
                    setEditingChallenge(challenge);
                    setEditForm({
                      title: challenge.title,
                      description: challenge.description,
                      difficulty: challenge.difficulty,
                      points: challenge.points,
                      duration: challenge.duration,
                    });
                  }}
                >
                  Edit
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  className="flex-1"
                  onClick={() => handleTogglePublish(challenge)}
                  disabled={isTogglingPublish === challenge.id}
                >
                  {isTogglingPublish === challenge.id
                    ? '...'
                    : challenge.isPublished ? 'Unpublish' : 'Publish'}
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  className="flex-1 text-red-600 hover:text-red-700"
                  onClick={() => handleDelete(challenge.id)}
                  disabled={isDeleting === challenge.id}
                >
                  {isDeleting === challenge.id ? 'Deleting...' : 'Delete'}
                </Button>
              </div>
            </Card>
          ))}
        </div>
      </div>

      {/* Create Challenge Modal */}
      {showCreateChallenge && (
        <div className="fixed inset-0 bg-black bg-opacity-50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl max-w-md w-full max-h-[90vh] overflow-y-auto">
            <div className="sticky top-0 bg-white border-b border-gray-200 px-6 py-4">
              <div className="flex items-center justify-between">
                <h3 className="font-semibold text-gray-900">Create New Challenge</h3>
                <button
                  onClick={() => setShowCreateChallenge(false)}
                  className="text-gray-400 hover:text-gray-600"
                >
                  ✕
                </button>
              </div>
            </div>

            <div className="p-6 space-y-4">
              {/* Challenge Type Selection */}
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-2">
                  Challenge Type
                </label>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                  {challengeTypes.map((type) => {
                    const Icon = type.icon;
                    return (
                      <button
                        key={type.id}
                        onClick={() => {
                          setSelectedChallengeType(type.id);
                          setChallengeForm({ ...challengeForm, type: type.id });
                        }}
                        className={`flex items-center space-x-2 p-3 rounded-lg border-2 transition-all ${selectedChallengeType === type.id
                          ? "border-[#2ECC71] bg-[#2ECC71]/5"
                          : "border-gray-200 hover:border-gray-300"
                          }`}
                      >
                        <div className={`w-8 h-8 rounded-lg flex items-center justify-center ${type.color}`}>
                          <Icon className="w-4 h-4" />
                        </div>
                        <span className="text-sm font-medium">{type.name}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {selectedChallengeType === "environmental" && (
                <label className="flex items-start gap-2 text-sm text-gray-700">
                  <input
                    type="checkbox"
                    checked={challengeForm.aiVerifiesPlant}
                    onChange={(e) => setChallengeForm({ ...challengeForm, aiVerifiesPlant: e.target.checked })}
                    className="mt-0.5"
                  />
                  <span>
                    Students must photograph a plant: let EcoLens approve or reject clear photos automatically.
                    Unclear photos, and photo challenges without this option, come to you for review.
                  </span>
                </label>
              )}

              {/* Predefined Challenges */}
              {selectedChallengeType && (
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    Or Choose from Templates
                  </label>
                  <div className="space-y-2">
                    {predefinedChallenges[selectedChallengeType as keyof typeof predefinedChallenges]?.map((template, index) => (
                      <button
                        key={index}
                        onClick={() => setChallengeForm({ ...challengeForm, title: template })}
                        className="w-full text-left p-2 text-sm text-gray-700 hover:bg-gray-50 rounded border border-gray-200"
                      >
                        {template}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Challenge Title */}
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-2">
                  Challenge Title
                </label>
                <input
                  type="text"
                  value={challengeForm.title}
                  onChange={(e) => setChallengeForm({ ...challengeForm, title: e.target.value })}
                  placeholder="Enter challenge title"
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                />
              </div>

              {/* Description */}
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-2">
                  Description
                </label>
                <textarea
                  value={challengeForm.description}
                  onChange={(e) => setChallengeForm({ ...challengeForm, description: e.target.value })}
                  placeholder="Describe the challenge objectives and instructions"
                  rows={3}
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                />
              </div>

              {/* Difficulty & Duration */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    Difficulty
                  </label>
                  <select
                    value={challengeForm.difficulty}
                    onChange={(e) => setChallengeForm({ ...challengeForm, difficulty: e.target.value })}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  >
                    <option value="EASY">Easy</option>
                    <option value="MEDIUM">Medium</option>
                    <option value="HARD">Hard</option>
                  </select>
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    Duration (days)
                  </label>
                  <input
                    type="number"
                    value={challengeForm.duration}
                    onChange={(e) => setChallengeForm({ ...challengeForm, duration: e.target.value })}
                    min="1"
                    max="30"
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  />
                </div>
              </div>

              {/* Points & Deadline */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    Points Reward
                  </label>
                  <input
                    type="number"
                    value={challengeForm.points}
                    onChange={(e) => setChallengeForm({ ...challengeForm, points: parseInt(e.target.value) })}
                    min="10"
                    max="500"
                    step="10"
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    Deadline
                  </label>
                  <input
                    type="date"
                    value={challengeForm.deadline}
                    onChange={(e) => setChallengeForm({ ...challengeForm, deadline: e.target.value })}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  />
                </div>
              </div>

              {/* Action Buttons */}
              <div className="flex items-center space-x-3 pt-4">
                <Button
                  onClick={handleCreateChallenge}
                  disabled={isCreating}
                  className="flex-1 bg-[#2ECC71] hover:bg-[#27AE60] text-white disabled:opacity-50"
                >
                  {isCreating ? (
                    <div className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin mr-2" />
                  ) : (
                    <Send className="w-4 h-4 mr-2" />
                  )}
                  {isCreating ? "Creating..." : "Assign to Class"}
                </Button>
                <Button
                  onClick={() => setShowCreateChallenge(false)}
                  variant="outline"
                  className="flex-1"
                >
                  Cancel
                </Button>
              </div>
            </div>
          </div>
        </div>
      )}
      {/* Edit Challenge Modal */}
      {editingChallenge && (
        <div className="fixed inset-0 bg-black bg-opacity-50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl max-w-md w-full max-h-[90vh] overflow-y-auto">
            <div className="sticky top-0 bg-white border-b border-gray-200 px-6 py-4">
              <div className="flex items-center justify-between">
                <h3 className="font-semibold text-gray-900">Edit Challenge</h3>
                <button
                  onClick={() => setEditingChallenge(null)}
                  className="text-gray-400 hover:text-gray-600"
                >
                  ✕
                </button>
              </div>
            </div>
            <div className="p-6 space-y-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-2">Title</label>
                <input
                  type="text"
                  value={editForm.title ?? ''}
                  onChange={e => setEditForm({ ...editForm, title: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-2">Description</label>
                <textarea
                  value={editForm.description ?? ''}
                  onChange={e => setEditForm({ ...editForm, description: e.target.value })}
                  rows={3}
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">Difficulty</label>
                  <select
                    value={editForm.difficulty ?? 'EASY'}
                    onChange={e => setEditForm({ ...editForm, difficulty: e.target.value })}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  >
                    <option value="EASY">Easy</option>
                    <option value="MEDIUM">Medium</option>
                    <option value="HARD">Hard</option>
                  </select>
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-2">Points</label>
                  <input
                    type="number"
                    value={editForm.points ?? 50}
                    onChange={e => setEditForm({ ...editForm, points: parseInt(e.target.value) })}
                    min="10" max="500" step="10"
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-[#2ECC71] focus:border-[#2ECC71]"
                  />
                </div>
              </div>
              <div className="flex items-center space-x-3 pt-4">
                <Button
                  onClick={handleSaveEdit}
                  disabled={isSavingEdit}
                  className="flex-1 bg-[#2ECC71] hover:bg-[#27AE60] text-white disabled:opacity-50"
                >
                  {isSavingEdit ? 'Saving...' : 'Save Changes'}
                </Button>
                <Button
                  onClick={() => setEditingChallenge(null)}
                  variant="outline"
                  className="flex-1"
                >
                  Cancel
                </Button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}