package com.backend.ecoally.repository;

import com.backend.ecoally.model.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
    /** Removes access codes that older versions stored in plain text. */
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update Teacher t set t.rolePassword = null where t.rolePassword is not null")
    int clearStoredRolePasswords();

    Optional<Teacher> findByUserId(Long userId);

    boolean existsByFacultyId(String facultyId);

    Optional<Teacher> findByFacultyId(String facultyId);
}
