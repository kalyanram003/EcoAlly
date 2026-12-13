package com.backend.ecoally.repository;

import com.backend.ecoally.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    /** SELECT ... FOR UPDATE: serialises concurrent changes to points, coins and streaks. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Student s where s.id = :id")
    Optional<Student> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Student s where s.userId = :userId")
    Optional<Student> lockByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);

    Optional<Student> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<Student> findAllByOrderByPointsDesc();

    long countByPointsGreaterThan(int points);

    long countByLastActiveDateBetween(LocalDateTime from, LocalDateTime to);
}
