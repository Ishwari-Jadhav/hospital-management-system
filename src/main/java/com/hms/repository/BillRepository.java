package com.hms.repository;

import com.hms.entity.Bill;
import com.hms.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    Optional<Bill> findByAppointmentId(Long appointmentId);

    @Query("SELECT b FROM Bill b " +
           "JOIN FETCH b.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "ORDER BY b.generatedAt DESC")
    List<Bill> findAllWithDetails();

    @EntityGraph(attributePaths = {"appointment", "appointment.patient", "appointment.patient.user", "appointment.doctor", "appointment.doctor.user", "appointment.doctor.department"})
    @Query("SELECT b FROM Bill b WHERE " +
           "(:status IS NULL OR b.paymentStatus = :status) AND " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(b.appointment.patient.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.appointment.doctor.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY b.generatedAt DESC")
    Page<Bill> searchBills(@Param("keyword") String keyword,
                           @Param("status") PaymentStatus status,
                           Pageable pageable);

    @Query("SELECT DISTINCT b FROM Bill b " +
           "JOIN FETCH b.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH b.payments " +
           "WHERE p.id = :patientId " +
           "ORDER BY b.generatedAt DESC")
    List<Bill> findByPatientIdWithDetails(@Param("patientId") Long patientId);

    @Query("SELECT b FROM Bill b " +
           "JOIN FETCH b.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH d.department " +
           "LEFT JOIN FETCH b.payments " +
           "WHERE b.id = :id")
    Optional<Bill> findByIdWithDetails(@Param("id") Long id);

    long countByPaymentStatus(PaymentStatus paymentStatus);

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Bill b WHERE b.paymentStatus = :status")
    BigDecimal sumTotalByPaymentStatus(@Param("status") PaymentStatus status);
}
