package com.backend.ecoally.controller;

import com.backend.ecoally.dto.response.ApiResponse;
import com.backend.ecoally.model.ChallengeSubmission;
import com.backend.ecoally.model.Student;
import com.backend.ecoally.model.User;
import com.backend.ecoally.repository.ChallengeSubmissionRepository;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RestController
@RequestMapping("/api/ecomap")
@RequiredArgsConstructor
public class EcoMapController {

    private final ChallengeSubmissionRepository submissionRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;

    /**
     * Returns all approved geo-tagged submissions for the EcoMap.
     * Each entry includes student name, plant species, photo, and coordinates.
     */
    @GetMapping("/pins")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getEcoMapPins(
            @RequestParam(required = false) String instituteId,
            @RequestParam(defaultValue = "100") int limit) {

        // Fetch approved submissions that have geo coordinates
        List<ChallengeSubmission> submissions = submissionRepository
                .findByStatusAndGeoLatIsNotNullAndGeoLngIsNotNullOrderByCreatedAtDesc(
                        ChallengeSubmission.SubmissionStatus.APPROVED, PageRequest.of(0, Math.max(1, Math.min(limit, 500))));

        List<ChallengeSubmission> page = submissions;

        // Batched lookups instead of two queries per pin
        Map<Long, Student> studentsById = new HashMap<>();
        studentRepository.findAllById(page.stream().map(ChallengeSubmission::getStudentId).distinct().toList())
                .forEach(s -> studentsById.put(s.getId(), s));
        Map<Long, User> usersById = new HashMap<>();
        userRepository.findAllById(studentsById.values().stream().map(Student::getUserId).toList())
                .forEach(u -> usersById.put(u.getId(), u));

        List<Map<String, Object>> pins = new ArrayList<>();

        for (ChallengeSubmission submission : page) {
            // Skip entries without coordinates
            if (submission.getGeoLat() == null || submission.getGeoLng() == null)
                continue;

            // Get student info
            Student student = studentsById.get(submission.getStudentId());
            if (student == null)
                continue;
            User user = usersById.get(student.getUserId());
            if (user == null)
                continue;

            // Filter by institute if requested (for school-level view)
            if (instituteId != null && !instituteId.equals(student.getInstituteId()))
                continue;

            Map<String, Object> pin = new LinkedHashMap<>();
            pin.put("submissionId", submission.getId());
            pin.put("lat", submission.getGeoLat());
            pin.put("lng", submission.getGeoLng());

            // Student info
            pin.put("studentName", user.getFullName());
            pin.put("instituteName", student.getInstituteName());
            pin.put("instituteCity", student.getInstituteCity());
            pin.put("studentTier", student.getTier());

            // Plant / eco info from ML
            pin.put("detectedSpecies", submission.getDetectedSpecies());
            pin.put("detectedCategory", submission.getDetectedCategory());
            pin.put("isNativeSpecies", submission.getIsNativeSpecies());
            pin.put("ecoScore", submission.getEcoScore());
            pin.put("bonusMultiplier", submission.getBonusMultiplier());

            // Photo thumbnail (first image from Cloudinary)
            if (submission.getMediaUrls() != null && !submission.getMediaUrls().isEmpty()) {
                pin.put("photoUrl", submission.getMediaUrls().get(0));
            }

            pin.put("submittedAt", submission.getCreatedAt());

            pins.add(pin);
        }

        return ResponseEntity.ok(ApiResponse.success(pins));
    }

    /**
     * Returns biodiversity stats for the map header.
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEcoMapStats() {
        // Counted by the database instead of loading up to 10,000 rows
        var approved = ChallengeSubmission.SubmissionStatus.APPROVED;
        long totalPins = submissionRepository.countByStatusAndGeoLatIsNotNullAndGeoLngIsNotNull(approved);
        long nativeSpeciesCount = submissionRepository.countByStatusAndGeoLatIsNotNullAndIsNativeSpeciesTrue(approved);
        long uniqueSpeciesCount = submissionRepository.countDistinctSpecies(approved);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPins", totalPins);
        stats.put("nativeSpeciesCount", nativeSpeciesCount);
        stats.put("uniqueSpeciesCount", uniqueSpeciesCount);

        return ResponseEntity.ok(ApiResponse.success(stats));
    }
}
