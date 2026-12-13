package com.hms.repository;

import com.hms.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @Query("SELECT p FROM Patient p JOIN FETCH p.user u ORDER BY u.fullName ASC")
    List<Patient> findAllWithUser();

    @EntityGraph(attributePaths = {"user"})
    @Query("SELECT p FROM Patient p WHERE " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(p.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(p.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(p.user.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(COALESCE(p.bloodGroup, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY p.user.fullName ASC")
    Page<Patient> searchPatients(@Param("keyword") String keyword, Pageable pageable);

    @Query("SELECT p FROM Patient p JOIN FETCH p.user u WHERE u.email = :email")
    Optional<Patient> findByUserEmail(@Param("email") String email);

    @Query("SELECT p FROM Patient p JOIN FETCH p.user WHERE p.id = :id")
    Optional<Patient> findByIdWithUser(@Param("id") Long id);
}
