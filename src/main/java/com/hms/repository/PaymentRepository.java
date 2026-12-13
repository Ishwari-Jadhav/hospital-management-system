package com.hms.repository;

import com.hms.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByBillIdOrderByPaidAtDesc(Long billId);

    boolean existsByTransactionReference(String transactionReference);

    Optional<Payment> findByTransactionReference(String transactionReference);

    @Query("SELECT pay FROM Payment pay " +
           "JOIN FETCH pay.bill b " +
           "JOIN FETCH b.appointment a " +
           "JOIN FETCH a.patient p JOIN FETCH p.user " +
           "ORDER BY pay.paidAt DESC")
    List<Payment> findAllWithDetails();
}
