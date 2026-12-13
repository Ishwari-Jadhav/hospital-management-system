package com.hms.repository;

import com.hms.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @Query("SELECT d FROM Doctor d JOIN FETCH d.user JOIN FETCH d.department ORDER BY d.user.fullName ASC")
    List<Doctor> findAllWithDetails();

    @EntityGraph(attributePaths = {"user", "department"})
    @Query("SELECT d FROM Doctor d WHERE " +
           "(:departmentId IS NULL OR d.department.id = :departmentId) AND " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(d.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(d.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(d.specialization) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(d.department.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY d.user.fullName ASC")
    Page<Doctor> searchDoctors(@Param("keyword") String keyword,
                               @Param("departmentId") Long departmentId,
                               Pageable pageable);

    @Query("SELECT d FROM Doctor d JOIN FETCH d.user u JOIN FETCH d.department WHERE u.enabled = true ORDER BY u.fullName ASC")
    List<Doctor> findAllActiveWithDetails();

    @Query("SELECT d FROM Doctor d JOIN FETCH d.user u JOIN FETCH d.department dept WHERE dept.id = :departmentId AND u.enabled = true ORDER BY u.fullName ASC")
    List<Doctor> findActiveByDepartmentId(@Param("departmentId") Long departmentId);

    @Query("SELECT d FROM Doctor d JOIN FETCH d.user u JOIN FETCH d.department WHERE u.email = :email")
    Optional<Doctor> findByUserEmail(@Param("email") String email);

    @Query("SELECT d FROM Doctor d JOIN FETCH d.user JOIN FETCH d.department WHERE d.id = :id")
    Optional<Doctor> findByIdWithDetails(@Param("id") Long id);
}
