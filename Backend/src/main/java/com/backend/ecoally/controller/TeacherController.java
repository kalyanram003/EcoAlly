package com.backend.ecoally.controller;

import com.backend.ecoally.dto.response.ApiResponse;
import com.backend.ecoally.exception.AppException;
import com.backend.ecoally.model.ChallengeSubmission;
import com.backend.ecoally.model.QuizAttempt;
import com.backend.ecoally.model.Student;
import com.backend.ecoally.model.Teacher;
import com.backend.ecoally.model.User;
import com.backend.ecoally.repository.ChallengeRepository;
import com.backend.ecoally.repository.ChallengeSubmissionRepository;
import com.backend.ecoally.repository.LearningMaterialRepository;
import com.backend.ecoally.repository.QuizAttemptRepository;
import com.backend.ecoally.repository.QuizRepository;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.repository.TeacherRepository;
import com.backend.ecoally.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/teacher")
@PreAuthorize("hasRole('TEACHER')")
@RequiredArgsConstructor
public class TeacherController {

    private final StudentRepository studentRepository;
    private final ChallengeSubmissionRepository submissionRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final UserRepository userRepository;
    private final QuizRepository quizRepository;
    private final ChallengeRepository challengeRepository;
    private final TeacherRepository teacherRepository;
    private final LearningMaterialRepository materialRepository;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOverview(
            @AuthenticationPrincipal User user) {

        long totalStudents = studentRepository.count();
        long pendingSubmissions = submissionRepository.countByStatus(
                ChallengeSubmission.SubmissionStatus.PENDING);
        long totalSubmissions = submissionRepository.count();
        long totalQuizAttempts = quizAttemptRepository.count();

        LocalDate today = LocalDate.now();
        long activeToday = studentRepository.countByLastActiveDateBetween(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());

        // ── Recent activity: 5 rows each, names resolved with batched lookups ──
        List<QuizAttempt> recentAttempts = quizAttemptRepository.findTop5ByOrderByCreatedAtDesc();
        List<ChallengeSubmission> recentSubmissions = submissionRepository.findTop5ByOrderByCreatedAtDesc();
        java.util.Set<Long> studentIds = new java.util.HashSet<>();
        recentAttempts.forEach(a -> studentIds.add(a.getStudentId()));
        recentSubmissions.forEach(x -> studentIds.add(x.getStudentId()));
        Map<Long, String> names = studentNames(studentIds);
        Map<Long, String> quizTitles = quizRepository.findAllById(
                        recentAttempts.stream().map(QuizAttempt::getQuizId).toList()).stream()
                .collect(Collectors.toMap(com.backend.ecoally.model.Quiz::getId,
                        com.backend.ecoally.model.Quiz::getTitle));
        Map<Long, String> challengeTitles = challengeRepository.findAllById(
                        recentSubmissions.stream().map(ChallengeSubmission::getChallengeId).toList()).stream()
                .collect(Collectors.toMap(com.backend.ecoally.model.Challenge::getId,
                        com.backend.ecoally.model.Challenge::getTitle));

        List<Map<String, Object>> enrichedAttempts = recentAttempts.stream().map(attempt -> {
            Map<String, Object> entry = new HashMap<>();
            entry.put("studentName", names.getOrDefault(attempt.getStudentId(), "Student"));
            entry.put("quizTitle", quizTitles.getOrDefault(attempt.getQuizId(), "Quiz"));
            entry.put("pointsEarned", attempt.getPointsEarned());
            entry.put("score", attempt.getScore());
            entry.put("submittedAt", attempt.getCreatedAt());
            return entry;
        }).collect(Collectors.toList());

        List<Map<String, Object>> enrichedSubmissions = recentSubmissions.stream().map(sub -> {
            Map<String, Object> entry = new HashMap<>();
            entry.put("studentName", names.getOrDefault(sub.getStudentId(), "Student"));
            entry.put("challengeTitle", challengeTitles.getOrDefault(sub.getChallengeId(), "Challenge"));
            entry.put("pointsEarned", sub.getPointsEarned());
            entry.put("status", sub.getStatus().toString());
            entry.put("submittedAt", sub.getCreatedAt());
            return entry;
        }).collect(Collectors.toList());

        // ── Top performers: one ranked query with LIMIT 5 ─────────────────────
        List<Map<String, Object>> topPerformers = studentRepository.findRanked(
                org.springframework.data.domain.PageRequest.of(0, 5)).stream().map(r -> {
            Map<String, Object> entry = new HashMap<>();
            entry.put("name", r.getFullName());
            entry.put("points", r.getPoints());
            entry.put("currentStreak", r.getCurrentStreak());
            entry.put("avatarUrl", r.getAvatarUrl());
            entry.put("tier", r.getTier());
            return entry;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("totalStudents", totalStudents);
        result.put("activeToday", activeToday);
        result.put("pendingSubmissions", pendingSubmissions);
        result.put("totalSubmissions", totalSubmissions);
        result.put("totalQuizAttempts", totalQuizAttempts);
        result.put("recentQuizAttempts", enrichedAttempts);
        result.put("recentChallengeSubmissions", enrichedSubmissions);
        result.put("topPerformers", topPerformers);

        // ── Headline stats for the overview cards ────────────────────────────────
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        result.put("completedChallenges", submissionRepository.countByStatusAndCreatedAtAfter(
                ChallengeSubmission.SubmissionStatus.APPROVED, now.minusDays(7)));
        // Same progress scale as the Students page: 2000 points = 100%
        result.put("averageProgress", (int) Math.round(studentRepository.averageCappedPoints() / 2000.0 * 100.0));
        result.put("materialsShared", materialRepository.countByCreatedByAndCreatedAtAfter(
                user.getId(), now.minusDays(30)));

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/students")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAllStudents(
            @AuthenticationPrincipal User user) {

        // One statement for every student, their name and their counts
        List<Map<String, Object>> result = studentRepository
                .findRanked(org.springframework.data.domain.Pageable.unpaged()).stream().map(r -> {
            Map<String, Object> entry = new HashMap<>();
            entry.put("id", r.getId());
            entry.put("name", r.getFullName());
            entry.put("email", r.getEmail() != null ? r.getEmail() : "");
            entry.put("avatarUrl", r.getAvatarUrl());
            entry.put("points", r.getPoints());
            entry.put("currentStreak", r.getCurrentStreak());
            entry.put("longestStreak", r.getLongestStreak());
            entry.put("quizzesCompleted", r.getQuizzesCompleted());
            entry.put("challengesCompleted", r.getChallengesCompleted());
            entry.put("level", r.getLevel());
            entry.put("tier", r.getTier());
            entry.put("lastActive", r.getLastActiveDate());
            return entry;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/quizzes")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getMyQuizzes(
            @AuthenticationPrincipal User user) {
        List<com.backend.ecoally.model.Quiz> quizzes = quizRepository.findByCreatedByOrderByCreatedAtDesc(user.getId());
        List<Map<String, Object>> result = quizzes.stream().map(q -> {
            Map<String, Object> entry = new java.util.HashMap<>();
            entry.put("id", q.getId());
            entry.put("title", q.getTitle());
            entry.put("description", q.getDescription());
            entry.put("topic", q.getTopic());
            entry.put("difficulty", q.getDifficulty());
            entry.put("questionCount", q.getQuestions() != null ? q.getQuestions().size() : 0);
            entry.put("isPublished", q.isPublished());
            entry.put("createdAt", q.getCreatedAt());
            long attempts = quizAttemptRepository.countByQuizId(q.getId());
            entry.put("totalAttempts", attempts);
            return entry;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/challenges")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getMyChallenges(
            @AuthenticationPrincipal User user) {
        List<com.backend.ecoally.model.Challenge> challenges = challengeRepository
                .findByCreatedByOrderByCreatedAtDesc(user.getId());
        List<Map<String, Object>> result = challenges.stream().map(c -> {
            Map<String, Object> entry = new java.util.HashMap<>();
            entry.put("id", c.getId());
            entry.put("title", c.getTitle());
            entry.put("description", c.getDescription());
            entry.put("type", c.getType());
            entry.put("difficulty", c.getDifficulty());
            entry.put("points", c.getPoints());
            entry.put("isPublished", c.isPublished());
            entry.put("createdAt", c.getCreatedAt());
            long submissions = submissionRepository.countByChallengeId(c.getId());
            entry.put("totalSubmissions", submissions);
            return entry;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    // ── Teacher Profile ─────────────────────────────────────────────────────────

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getProfile(
            @AuthenticationPrincipal User user) {
        Teacher teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> AppException.notFound("Teacher not found"));
        Map<String, Object> profile = new HashMap<>();
        profile.put("fullName", user.getFullName());
        profile.put("email", user.getEmail());
        profile.put("instituteName", teacher.getInstituteName());
        profile.put("instituteCity", teacher.getInstituteCity());
        profile.put("facultyId", teacher.getFacultyId());
        profile.put("department", teacher.getDepartment());
        profile.put("specialization", teacher.getSpecialization());
        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateProfile(
            @RequestBody Map<String, String> req,
            @AuthenticationPrincipal User user) {
        Teacher teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> AppException.notFound("Teacher not found"));

        if (req.containsKey("fullName")) {
            String full = req.get("fullName").trim();
            int space = full.indexOf(' ');
            if (space > 0) {
                user.setFirstName(full.substring(0, space));
                user.setLastName(full.substring(space + 1));
            } else {
                user.setFirstName(full);
                user.setLastName("");
            }
        }
        if (req.containsKey("department"))
            teacher.setDepartment(req.get("department"));
        if (req.containsKey("specialization"))
            teacher.setSpecialization(req.get("specialization"));

        userRepository.save(user);
        teacherRepository.save(teacher);

        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Profile updated")));
    }

    // ── Teacher Reports ──────────────────────────────────────────────────────────

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getReports(
            @AuthenticationPrincipal User user) {

        // Quiz stats
        long totalQuizAttempts = quizAttemptRepository.count();
        long totalQuizzes = quizRepository.count();

        // Challenge submission counts
        long approved = submissionRepository.countByStatus(
                ChallengeSubmission.SubmissionStatus.APPROVED);
        long rejected = submissionRepository.countByStatus(
                ChallengeSubmission.SubmissionStatus.REJECTED);
        long pending = submissionRepository.countByStatus(
                ChallengeSubmission.SubmissionStatus.PENDING);

        // Top students
        List<Map<String, Object>> topStudents = studentRepository.findRanked(
                org.springframework.data.domain.PageRequest.of(0, 10)).stream().map(r -> {
            Map<String, Object> e = new HashMap<>();
            e.put("name", r.getFullName());
            e.put("points", r.getPoints());
            e.put("level", r.getLevel());
            e.put("tier", r.getTier());
            return e;
        }).collect(Collectors.toList());

        Map<String, Object> report = new HashMap<>();
        report.put("totalQuizAttempts", totalQuizAttempts);
        report.put("totalQuizzes", totalQuizzes);
        report.put("approvedSubmissions", approved);
        report.put("rejectedSubmissions", rejected);
        report.put("pendingSubmissions", pending);
        report.put("topStudents", topStudents);

        return ResponseEntity.ok(ApiResponse.success(report));
    }

    /** Student id -> display name, in two queries however many ids there are. */
    private Map<Long, String> studentNames(java.util.Collection<Long> studentIds) {
        List<Student> list = studentRepository.findAllById(studentIds);
        Map<Long, User> usersById = userRepository.findAllById(list.stream().map(Student::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, String> out = new HashMap<>();
        for (Student st : list) {
            User u = usersById.get(st.getUserId());
            out.put(st.getId(), u != null ? u.getFullName() : "Student");
        }
        return out;
    }
}
