package com.backend.ecoally.config;

import com.backend.ecoally.model.*;
import com.backend.ecoally.repository.*;
import com.backend.ecoally.service.PointsService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Sample data so a demo of the app is never empty: the demo student and
 * teacher accounts, classmates for the leaderboard, quiz attempts, challenge
 * submissions (approved ones become Eco Map pins, pending ones fill the
 * teacher's review queue), classes, learning materials and Awake Map reports.
 *
 * Runs after {@link DataSeeder} (which creates the quizzes, challenges and
 * quests). Every part only fills what is still empty, so restarts add nothing,
 * and any failure is logged without stopping the server from starting.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.demo-data", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder {

    private static final String SCHOOL = "EcoAlly Demo School";
    private static final String SCHOOL_CITY = "Hyderabad";
    private static final String SCHOOL_ID = "DEMO001";
    private static final String CLASSMATE_MARKER = "demo.aarav";
    private static final String IMG = "https://eco-ally.vercel.app/images/";

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final QuizRepository quizRepository;
    private final ChallengeRepository challengeRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final ChallengeSubmissionRepository submissionRepository;
    private final ClassGroupRepository classGroupRepository;
    private final LearningMaterialRepository materialRepository;
    private final AwakeReportRepository awakeReportRepository;
    private final PointsService pointsService;
    private final PasswordEncoder passwordEncoder;
    private final PlatformTransactionManager transactionManager;
    private final EntityManager entityManager;

    @Bean
    @Order(2)
    public CommandLineRunner seedDemoData() {
        return args -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> seed());
                log.info("Demo data check finished");
            } catch (Exception e) {
                log.error("Demo data seeding failed; the app keeps running without it", e);
            }
        };
    }

    private record StudentSeed(String email, String username, String password, String first, String last,
                               int points, int coins, int streak, int longest, int activeDaysAgo,
                               String roll, List<String> items) {}

    private void seed() {
        Random rnd = new Random(42); // fixed seed: same sample data on every fresh database

        // ── Accounts ────────────────────────────────────────────────────────
        List<StudentSeed> demoStudents = List.of(
                new StudentSeed("student@gmail.com", "student", "Student@123", "Demo", "Student",
                        1240, 180, 6, 12, 0, "S001", List.of("green_frame", "fire_streak")),
                new StudentSeed("Student1@gmail.com", "student1", "Student1@123", "Demo", "Student One",
                        860, 95, 3, 8, 0, "S002", List.of("green_frame")));
        List<StudentSeed> classmates = List.of(
                new StudentSeed("aarav.sharma@example.com", CLASSMATE_MARKER, null, "Aarav", "Sharma",
                        2450, 320, 14, 21, 0, "S003", List.of("golden_frame", "lightning_streak")),
                new StudentSeed("diya.reddy@example.com", "demo.diya", null, "Diya", "Reddy",
                        1980, 260, 9, 15, 0, "S004", List.of("green_frame", "forest_wallpaper")),
                new StudentSeed("ishaan.verma@example.com", "demo.ishaan", null, "Ishaan", "Verma",
                        1620, 210, 5, 11, 1, "S005", List.of("fire_streak")),
                new StudentSeed("ananya.rao@example.com", "demo.ananya", null, "Ananya", "Rao",
                        1105, 140, 4, 9, 0, "S006", List.of("ocean_wallpaper")),
                new StudentSeed("kabir.nair@example.com", "demo.kabir", null, "Kabir", "Nair",
                        720, 80, 2, 6, 1, "S007", List.of()),
                new StudentSeed("meera.iyer@example.com", "demo.meera", null, "Meera", "Iyer",
                        540, 60, 1, 5, 2, "S008", List.of("green_frame")),
                new StudentSeed("rohan.gupta@example.com", "demo.rohan", null, "Rohan", "Gupta",
                        380, 40, 0, 4, 4, "S009", List.of()),
                new StudentSeed("saanvi.patel@example.com", "demo.saanvi", null, "Saanvi", "Patel",
                        210, 25, 1, 3, 0, "S010", List.of()));

        List<Student> allStudents = new ArrayList<>();
        for (StudentSeed s : demoStudents) allStudents.add(ensureStudent(s));
        if (!userRepository.existsByUsername(CLASSMATE_MARKER)) {
            for (StudentSeed s : classmates) allStudents.add(ensureStudent(s));
        } else {
            for (StudentSeed s : classmates) {
                userRepository.findByUsername(s.username())
                        .flatMap(u -> studentRepository.findByUserId(u.getId()))
                        .ifPresent(allStudents::add);
            }
        }
        User teacherUser = ensureTeacher();
        Teacher teacher = teacherRepository.findByUserId(teacherUser.getId()).orElseThrow();

        // ── Seeded quizzes and challenges belong to the demo teacher ───────
        // (the teacher's Quizzes and Challenges tabs list what the teacher created)
        List<Quiz> quizzes = quizRepository.findByIsPublishedTrue();
        for (Quiz q : quizzes) if (q.getCreatedBy() == null) q.setCreatedBy(teacherUser.getId());
        List<Challenge> challenges = challengeRepository.findByIsPublishedTrue();
        for (Challenge c : challenges) if (c.getCreatedBy() == null) c.setCreatedBy(teacherUser.getId());

        // ── Quiz attempts ───────────────────────────────────────────────────
        if (!quizzes.isEmpty()) {
            for (Student st : allStudents) {
                if (quizAttemptRepository.countByStudentId(st.getId()) > 0) continue;
                int n = Math.min(quizzes.size(), 2 + st.getPoints() / 600);
                List<Quiz> shuffled = new ArrayList<>(quizzes);
                Collections.shuffle(shuffled, rnd);
                for (int i = 0; i < n; i++) {
                    Quiz quiz = shuffled.get(i);
                    int total = Math.max(1, quiz.getQuestions() == null ? 5 : quiz.getQuestions().size());
                    int correct = Math.max(1, total - rnd.nextInt(Math.min(3, total)));
                    int score = Math.round((float) correct / total * 100);
                    QuizAttempt a = new QuizAttempt();
                    a.setStudentId(st.getId());
                    a.setQuizId(quiz.getId());
                    a.setTotalQuestions(total);
                    a.setCorrectAnswers(correct);
                    a.setScore(score);
                    a.setPointsEarned(pointsService.calculateQuizRewards(quiz.getDifficulty().name(), score).get("points"));
                    a.setAnswers(new HashMap<>());
                    a.setTimeTaken(120 + rnd.nextInt(360));
                    backdate(quizAttemptRepository.save(a), rnd.nextInt(20) + 1);
                }
            }
        }

        // ── Challenge submissions (approved = Eco Map pins, pending = review queue) ──
        record Spot(double lat, double lng, String category, String species, Boolean nativeSpecies, String photo) {}
        List<Spot> spots = List.of(
                new Spot(17.4239, 78.4738, "water_body", null, null, "stream"),
                new Spot(17.4126, 78.4071, "urban_green", null, null, "canopy"),
                new Spot(17.3616, 78.4747, "plant", "Neem (Azadirachta indica)", true, "seedling"),
                new Spot(17.4435, 78.3772, "waste", null, null, "litter"),
                new Spot(17.4483, 78.3915, "wildlife", "Common Tiger butterfly", true, "monarch"),
                new Spot(17.3850, 78.4867, "plant", "Peepal (Ficus religiosa)", true, "planting"),
                new Spot(17.4065, 78.4772, "urban_green", null, null, "sunforest"),
                new Spot(17.4400, 78.4983, "wildlife", "Indian honey bee", true, "bee"),
                new Spot(17.3730, 78.5190, "plant", "Tulsi (Ocimum tenuiflorum)", true, "girl-plant"),
                new Spot(17.4947, 78.3996, "water_body", null, null, "river"));
        String[] notes = {
                "Planted saplings with my neighbours near the lake path.",
                "Collected two bags of plastic from the park and sorted them for recycling.",
                "Spotted this near our school garden and logged it.",
                "Started a small compost bin at home for kitchen waste.",
                "Our class cleaned the area around the school gate."};
        if (!challenges.isEmpty()) {
            int spotIndex = 0;
            for (int idx = 0; idx < allStudents.size(); idx++) {
                Student st = allStudents.get(idx);
                if (!submissionRepository.findByStudentId(st.getId()).isEmpty()) continue;
                int approved = Math.min(challenges.size(), 1 + st.getPoints() / 800);
                List<Challenge> shuffled = new ArrayList<>(challenges);
                Collections.shuffle(shuffled, rnd);
                for (int i = 0; i < approved + 1 && i < shuffled.size(); i++) {
                    Challenge ch = shuffled.get(i);
                    boolean pending = i == approved; // last one per student waits for review
                    Spot spot = spots.get(spotIndex++ % spots.size());
                    ChallengeSubmission sub = new ChallengeSubmission();
                    sub.setStudentId(st.getId());
                    sub.setChallengeId(ch.getId());
                    sub.setMediaUrls(List.of(IMG + spot.photo() + "-800.webp"));
                    sub.setNotes(notes[rnd.nextInt(notes.length)]);
                    sub.setGeoLat(spot.lat());
                    sub.setGeoLng(spot.lng());
                    sub.setDetectedCategory(spot.category());
                    sub.setDetectedSpecies(spot.species());
                    sub.setIsNativeSpecies(spot.nativeSpecies());
                    if (pending) {
                        // EcoLens sends 40-69 scores to the teacher for a decision
                        sub.setEcoScore(40.0 + rnd.nextInt(30));
                        sub.setStatus(ChallengeSubmission.SubmissionStatus.PENDING);
                    } else {
                        sub.setEcoScore(70.0 + rnd.nextInt(26));
                        sub.setStatus(ChallengeSubmission.SubmissionStatus.APPROVED);
                        sub.setPointsEarned(ch.getPoints());
                        sub.setReviewedBy(teacherUser.getId());
                        sub.setReviewedAt(LocalDateTime.now().minusDays(rnd.nextInt(10) + 1));
                        sub.setReviewNotes("Great work, approved!");
                    }
                    backdate(submissionRepository.save(sub), pending ? rnd.nextInt(2) : rnd.nextInt(25) + 2);
                }
            }
        }

        // ── Classes ─────────────────────────────────────────────────────────
        if (classGroupRepository.findByTeacherIdOrderByCreatedAtDesc(teacher.getId()).isEmpty()) {
            List<Long> ids = allStudents.stream().map(Student::getId).toList();
            classGroupRepository.save(classGroup("Grade 8 - A", "Environmental Science",
                    "Mon, Wed, Fri - 9:00 AM", teacher.getId(), ids.subList(0, Math.min(6, ids.size()))));
            classGroupRepository.save(classGroup("Grade 8 - B", "Environmental Science",
                    "Tue, Thu - 11:00 AM", teacher.getId(), ids.subList(Math.min(6, ids.size()), ids.size())));
        }

        // ── Learning materials (links checked when written) ─────────────────
        if (materialRepository.findByCreatedByOrderByCreatedAtDesc(teacherUser.getId()).isEmpty()) {
            Object[][] materials = {
                    {"Causes and Effects of Climate Change", "National Geographic explains what drives climate change and how it affects the planet.", "VIDEO", "https://www.youtube.com/watch?v=G4H1N_yXBiA", "Climate Change", "EASY", List.of("climate", "video")},
                    {"What is climate change?", "A short United Nations guide to the causes and effects of climate change.", "ARTICLE", "https://www.un.org/en/climatechange/what-is-climate-change", "Climate Change", "EASY", List.of("climate", "basics")},
                    {"NASA: Climate Change", "Evidence, causes and the latest data on Earth's changing climate from NASA.", "LINK", "https://science.nasa.gov/climate-change/", "Climate Change", "MEDIUM", List.of("climate", "data")},
                    {"Reducing and Recycling Basics", "How reducing, reusing and recycling cut waste, from the US EPA.", "ARTICLE", "https://www.epa.gov/recycle", "Waste Management", "EASY", List.of("recycling", "waste")},
                    {"Composting at Home", "Step-by-step guide to turning kitchen and garden waste into compost.", "ARTICLE", "https://www.epa.gov/recycle/composting-home", "Waste Management", "MEDIUM", List.of("compost", "activity")},
                    {"Saving Water with WaterSense", "Simple ways to use less water at home and at school.", "LINK", "https://www.epa.gov/watersense", "Water Conservation", "EASY", List.of("water")},
                    {"Biodiversity", "National Geographic Education on the variety of life and why it matters.", "ARTICLE", "https://education.nationalgeographic.org/resource/biodiversity/", "Biodiversity", "MEDIUM", List.of("biodiversity", "wildlife")},
                    {"ActNow: 10 Actions for the Planet", "Everyday actions from the United Nations campaign that anyone can take.", "LINK", "https://www.un.org/en/actnow/ten-actions", "Sustainable Living", "EASY", List.of("actions", "lifestyle")},
            };
            for (Object[] m : materials) {
                LearningMaterial lm = new LearningMaterial();
                lm.setTitle((String) m[0]);
                lm.setDescription((String) m[1]);
                lm.setType((String) m[2]);
                lm.setUrl((String) m[3]);
                lm.setTopic((String) m[4]);
                lm.setDifficulty((String) m[5]);
                @SuppressWarnings("unchecked") List<String> tags = (List<String>) m[6];
                lm.setTags(new ArrayList<>(tags));
                lm.setPublished(true);
                lm.setCreatedBy(teacherUser.getId());
                materialRepository.save(lm);
            }
        }

        // ── Awake Map reports ───────────────────────────────────────────────
        if (awakeReportRepository.count() == 0 && allStudents.size() >= 4) {
            Object[][] reports = {
                    {17.4239, 78.4738, "Plastic bottles and wrappers piling up along the lake walkway.", "litter", null, 0},
                    {17.4435, 78.3772, "Overflowing garbage bin next to the bus stop, waste spilling onto the road.", "litter", null, 1},
                    {17.3850, 78.4867, "Construction debris dumped on the footpath near the market.", "litter", null, 2},
                    {17.4126, 78.4071, "Litter scattered across the park lawn after the weekend.", "litter", "kids-dig", 3},
                    {17.4065, 78.4772, "Dry leaves and waste blocking the storm drain.", "stream", "river", 0},
            };
            for (Object[] r : reports) {
                Student reporter = allStudents.get((Integer) r[5]);
                User ru = userRepository.findById(reporter.getUserId()).orElseThrow();
                AwakeReport rep = new AwakeReport();
                rep.setReporterId(ru.getId());
                rep.setReporterName(ru.getFullName());
                rep.setLat((Double) r[0]);
                rep.setLng((Double) r[1]);
                rep.setDescription((String) r[2]);
                rep.setBeforePhotoUrl(IMG + r[3] + "-800.webp");
                if (r[4] != null) {
                    rep.setStatus(AwakeReport.ReportStatus.RESOLVED);
                    rep.setAfterPhotoUrl(IMG + r[4] + "-800.webp");
                    rep.setResolvedAt(LocalDateTime.now().minusDays(1));
                    rep.setResolvedByUserId(ru.getId());
                    rep.setResolvedByName(ru.getFullName());
                }
                backdate(awakeReportRepository.save(rep), 2 + rnd.nextInt(6));
            }
        }
    }

    private Student ensureStudent(StudentSeed s) {
        User user = userRepository.findByEmail(s.email()).orElse(null);
        boolean fresh = user == null;
        if (fresh) {
            user = new User();
            user.setEmail(s.email());
            user.setUsername(s.username());
            // Classmates get an unguessable password: they exist for the leaderboard only
            user.setPassword(passwordEncoder.encode(s.password() != null ? s.password() : UUID.randomUUID().toString()));
            user.setUserType(User.UserType.STUDENT);
            user.setFirstName(s.first());
            user.setLastName(s.last());
            user.setCity(SCHOOL_CITY);
            user = userRepository.save(user);
        }
        final User u = user;
        Student st = studentRepository.findByUserId(u.getId()).orElseGet(() -> {
            Student n = new Student();
            n.setUserId(u.getId());
            n.setInstituteName(SCHOOL);
            n.setInstituteCity(SCHOOL_CITY);
            n.setInstituteId(SCHOOL_ID);
            n.setGradeYear("8");
            n.setSectionCourse("A");
            return n;
        });
        // Fill gamification stats only while the account is still untouched
        if (st.getPoints() == 0 && (st.getId() == null || quizAttemptRepository.countByStudentId(st.getId()) == 0)) {
            st.setAcademicRollNo(s.roll());
            st.setPoints(s.points());
            st.setCoins(s.coins());
            st.setCurrentStreak(s.streak());
            st.setLongestStreak(s.longest());
            st.setStreakShields(1);
            st.setLevel(pointsService.calculateLevel(s.points()));
            st.setTier(pointsService.calculateTier(s.points()));
            st.setLastActiveDate(LocalDate.now().minusDays(s.activeDaysAgo()).atTime(9, 0));
            st.setOwnedItems(new ArrayList<>(s.items()));
        }
        return studentRepository.save(st);
    }

    private User ensureTeacher() {
        User user = userRepository.findByEmail("teacher@gmail.com").orElseGet(() -> {
            User n = new User();
            n.setEmail("teacher@gmail.com");
            n.setUsername("teacher");
            n.setPassword(passwordEncoder.encode("teacher@123"));
            n.setUserType(User.UserType.TEACHER);
            n.setFirstName("Demo");
            n.setLastName("Teacher");
            n.setCity(SCHOOL_CITY);
            return userRepository.save(n);
        });
        if (teacherRepository.findByUserId(user.getId()).isEmpty()) {
            Teacher t = new Teacher();
            t.setUserId(user.getId());
            t.setInstituteName(SCHOOL);
            t.setInstituteCity(SCHOOL_CITY);
            t.setInstituteId(SCHOOL_ID);
            t.setFacultyId(teacherRepository.existsByFacultyId("T001") ? "T001-" + user.getId() : "T001");
            t.setDepartment("Science");
            teacherRepository.save(t);
        }
        return user;
    }

    private ClassGroup classGroup(String name, String subject, String schedule, Long teacherId, List<Long> studentIds) {
        ClassGroup g = new ClassGroup();
        g.setName(name);
        g.setSubject(subject);
        g.setSchedule(schedule);
        g.setTeacherId(teacherId);
        g.setStudentIds(new ArrayList<>(studentIds));
        return g;
    }

    /** createdAt is set by auditing on save; move it back so activity feeds look spread out. */
    private void backdate(Object entity, int daysAgo) {
        entityManager.flush();
        String name = entity.getClass().getSimpleName();
        Long id = switch (entity) {
            case QuizAttempt a -> a.getId();
            case ChallengeSubmission s -> s.getId();
            case AwakeReport r -> r.getId();
            default -> null;
        };
        if (id == null) return;
        LocalDateTime when = LocalDateTime.now().minusDays(daysAgo).withHour(10).withMinute(0);
        entityManager.createQuery("update " + name + " e set e.createdAt = :d, e.updatedAt = :d where e.id = :id")
                .setParameter("d", when).setParameter("id", id).executeUpdate();
    }
}
