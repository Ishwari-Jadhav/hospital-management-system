package com.hms.repository;

import com.hms.entity.MedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {

    Optional<MedicalRecord> findByAppointmentId(Long appointmentId);

    @Query("SELECT m FROM MedicalRecord m " +
           "JOIN FETCH m.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "WHERE p.id = :patientId " +
           "ORDER BY m.recordedAt DESC")
    List<MedicalRecord> findByPatientIdWithDetails(@Param("patientId") Long patientId);

    @Query("SELECT m FROM MedicalRecord m " +
           "JOIN FETCH m.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "WHERE d.id = :doctorId " +
           "ORDER BY m.recordedAt DESC")
    List<MedicalRecord> findByDoctorIdWithDetails(@Param("doctorId") Long doctorId);

    @Query("SELECT m FROM MedicalRecord m " +
           "JOIN FETCH m.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "WHERE d.id = :doctorId AND p.id = :patientId " +
           "ORDER BY m.recordedAt DESC")
    List<MedicalRecord> findByDoctorIdAndPatientIdWithDetails(@Param("doctorId") Long doctorId,
                                                               @Param("patientId") Long patientId);

    @Query("SELECT m FROM MedicalRecord m " +
           "JOIN FETCH m.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "WHERE m.id = :id")
    Optional<MedicalRecord> findByIdWithDetails(@Param("id") Long id);
}
