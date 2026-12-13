package com.hms.repository;

import com.hms.entity.Appointment;
import com.hms.enums.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    List<Appointment> findAllWithDetails();

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user", "doctor.department", "medicalRecord", "bill"})
    @Query("SELECT a FROM Appointment a WHERE " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:appointmentDate IS NULL OR a.appointmentDate = :appointmentDate) AND " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(a.patient.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(a.doctor.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(a.doctor.department.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(a.reason) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    Page<Appointment> searchAppointments(@Param("keyword") String keyword,
                                         @Param("status") AppointmentStatus status,
                                         @Param("appointmentDate") LocalDate appointmentDate,
                                         Pageable pageable);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "WHERE p.id = :patientId " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    List<Appointment> findByPatientIdWithDetails(@Param("patientId") Long patientId);
    
    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "WHERE p.id = :patientId " +
           "AND a.status = :status " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    List<Appointment> findByPatientIdAndStatusWithDetails(@Param("patientId") Long patientId,
                                                          @Param("status") AppointmentStatus status);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "WHERE d.id = :doctorId " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    List<Appointment> findByDoctorIdWithDetails(@Param("doctorId") Long doctorId);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "WHERE d.id = :doctorId AND a.appointmentDate = :appointmentDate " +
           "ORDER BY a.appointmentTime ASC")
    List<Appointment> findByDoctorIdAndDateWithDetails(@Param("doctorId") Long doctorId,
                                                       @Param("appointmentDate") LocalDate appointmentDate);

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user", "doctor.department", "medicalRecord", "bill"})
    @Query("SELECT a FROM Appointment a WHERE " +
           "a.doctor.id = :doctorId AND " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:appointmentDate IS NULL OR a.appointmentDate = :appointmentDate) AND " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(a.patient.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(a.reason) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    Page<Appointment> searchDoctorAppointments(@Param("doctorId") Long doctorId,
                                               @Param("keyword") String keyword,
                                               @Param("status") AppointmentStatus status,
                                               @Param("appointmentDate") LocalDate appointmentDate,
                                               Pageable pageable);

    @Query("SELECT a FROM Appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH a.medicalRecord LEFT JOIN FETCH a.bill " +
           "WHERE a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            AppointmentStatus excludedStatus
    );

    boolean existsByPatientIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
            Long patientId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            AppointmentStatus excludedStatus
    );

    @Query("SELECT a.appointmentTime FROM Appointment a " +
           "WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date " +
           "AND a.status <> com.hms.enums.AppointmentStatus.CANCELLED")
    List<LocalTime> findBookedTimesForDoctorOnDate(@Param("doctorId") Long doctorId,
                                                   @Param("date") LocalDate date);

    long countByStatus(AppointmentStatus status);

    long countByAppointmentDate(LocalDate appointmentDate);

    boolean existsByDoctorId(Long doctorId);

    boolean existsByPatientId(Long patientId);

    long countByDoctorIdAndStatus(Long doctorId, AppointmentStatus status);

    long countByDoctorIdAndAppointmentDate(Long doctorId, LocalDate appointmentDate);

    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);

    long countByPatientIdAndStatus(Long patientId, AppointmentStatus status);
}
