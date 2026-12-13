package com.backend.ecoally.controller;

import com.backend.ecoally.dto.response.ApiResponse;
import com.backend.ecoally.exception.AppException;
import com.backend.ecoally.model.ClassGroup;
import com.backend.ecoally.model.Teacher;
import com.backend.ecoally.model.User;
import com.backend.ecoally.repository.ClassGroupRepository;
import com.backend.ecoally.repository.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teacher/classes")
@PreAuthorize("hasRole('TEACHER')")
@RequiredArgsConstructor
public class ClassController {

    private final ClassGroupRepository classGroupRepository;
    private final TeacherRepository teacherRepository;

    private Teacher currentTeacher(User user) {
        return teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> AppException.notFound("Teacher not found"));
    }

    /** Loads a class and checks that it belongs to the calling teacher. */
    private ClassGroup ownedClass(Long id, User user) {
        ClassGroup cls = classGroupRepository.findById(id)
                .orElseThrow(() -> AppException.notFound("Class not found"));
        if (!cls.getTeacherId().equals(currentTeacher(user).getId())) {
            throw AppException.forbidden("Access denied");
        }
        return cls;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ClassGroup>>> getMyClasses(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(
                classGroupRepository.findByTeacherIdOrderByCreatedAtDesc(currentTeacher(user).getId())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ClassGroup>> createClass(
            @RequestBody ClassGroup req,
            @AuthenticationPrincipal User user) {
        req.setId(null); // always a new row: a client-sent id must not overwrite another class
        req.setTeacherId(currentTeacher(user).getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(classGroupRepository.save(req)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ClassGroup>> updateClass(
            @PathVariable Long id,
            @RequestBody ClassGroup req,
            @AuthenticationPrincipal User user) {
        ClassGroup cls = ownedClass(id, user);
        cls.setName(req.getName());
        cls.setSubject(req.getSubject());
        cls.setSchedule(req.getSchedule());
        cls.setStudentIds(req.getStudentIds());
        return ResponseEntity.ok(ApiResponse.success(classGroupRepository.save(cls)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteClass(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        classGroupRepository.delete(ownedClass(id, user));
        return ResponseEntity.ok(ApiResponse.success("Deleted", null));
    }
}
