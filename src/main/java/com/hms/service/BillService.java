package com.hms.service;

import com.hms.dto.BillItemDto;
import com.hms.dto.BillUpdateDto;
import com.hms.entity.Bill;
import com.hms.entity.BillItem;
import com.hms.entity.Patient;
import com.hms.entity.Payment;
import com.hms.enums.PaymentMethod;
import com.hms.enums.PaymentStatus;
import com.hms.enums.TransactionStatus;
import com.hms.exception.BusinessValidationException;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.BillRepository;
import com.hms.repository.PaymentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class BillService {

    private final BillRepository billRepository;
    private final PaymentRepository paymentRepository;
    private final PatientService patientService;

    public BillService(BillRepository billRepository,
                       PaymentRepository paymentRepository,
                       PatientService patientService) {
        this.billRepository = billRepository;
        this.paymentRepository = paymentRepository;
        this.patientService = patientService;
    }

    public List<Bill> findAll() {
        return billRepository.findAllWithDetails();
    }

    public Page<Bill> searchPaged(String keyword, PaymentStatus status, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return billRepository.searchBills(cleanKeyword, status, PageRequest.of(Math.max(0, page), size));
    }

    public List<Bill> findByPatientEmail(String email) {
        Patient patient = patientService.findByEmail(email);
        return billRepository.findByPatientIdWithDetails(patient.getId());
    }

    @Transactional(readOnly = true)
    public Bill findById(Long id) {
        Bill bill = billRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with ID: " + id));
        bill.getItems().size();
        bill.getPayments().size();
        return bill;
    }

    @Transactional(readOnly = true)
    public Bill findByIdForPatient(Long billId, String patientEmail) {
        Bill bill = findById(billId);
        if (!bill.getAppointment().getPatient().getUser().getEmail().equals(patientEmail)) {
            throw new AccessDeniedException("You are not authorized to view this invoice.");
        }
        return bill;
    }

    @Transactional
    public void addItem(Long billId, BillItemDto dto) {
        Bill bill = findById(billId);
        if (bill.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new BusinessValidationException("Only PENDING bills can have billing items added.");
        }
        BillItem item = new BillItem(
                bill,
                dto.getDescription().trim(),
                dto.getQuantity(),
                dto.getUnitPrice()
        );
        bill.getItems().add(item);
        bill.recalculateTotal();
        billRepository.save(bill);
    }

    @Transactional
    public void removeItem(Long billId, Long itemId) {
        Bill bill = findById(billId);
        if (bill.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new BusinessValidationException("Only PENDING bills can have billing items removed.");
        }
        boolean removed = bill.getItems().removeIf(item -> item.getId().equals(itemId));
        if (!removed) {
            throw new ResourceNotFoundException("Billing item not found with ID: " + itemId);
        }
        bill.recalculateTotal();
        billRepository.save(bill);
    }

    @Transactional
    public void updateCharges(Long billId, BillUpdateDto dto) {
        Bill bill = findById(billId);
        if (bill.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new BusinessValidationException("Only PENDING bills can be modified.");
        }
        bill.setMedicineCharges(dto.getMedicineCharges() != null ? dto.getMedicineCharges() : BigDecimal.ZERO);
        bill.setOtherCharges(dto.getOtherCharges() != null ? dto.getOtherCharges() : BigDecimal.ZERO);
        bill.recalculateTotal();
        billRepository.save(bill);
    }

    @Transactional
    public void markAsPaid(Long billId) {
        String generatedRef = "TXN-" + billId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        markAsPaid(billId, PaymentMethod.CASH, generatedRef);
    }

    @Transactional
    public void markAsPaid(Long billId, PaymentMethod method, String transactionReference) {
        Bill bill = findById(billId);
        if (bill.getPaymentStatus() == PaymentStatus.PAID) {
            throw new BusinessValidationException("This bill is already marked as paid.");
        }
        if (bill.getPaymentStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessValidationException("Cancelled bills cannot be marked as paid.");
        }
        if (paymentRepository.existsByTransactionReference(transactionReference)) {
            throw new BusinessValidationException("Duplicate transaction reference: " + transactionReference);
        }

        LocalDateTime now = LocalDateTime.now();
        bill.setPaymentStatus(PaymentStatus.PAID);
        bill.setPaidAt(now);
        billRepository.save(bill);

        Payment payment = new Payment();
        payment.setBill(bill);
        payment.setAmount(bill.getTotalAmount());
        payment.setPaymentMethod(method != null ? method : PaymentMethod.CASH);
        payment.setTransactionReference(transactionReference);
        payment.setStatus(TransactionStatus.SUCCESS);
        payment.setRemarks("Demo invoice settlement");
        payment.setPaidAt(now);
        paymentRepository.save(payment);
    }

    @Transactional
    public void cancelBill(Long billId) {
        Bill bill = findById(billId);
        if (bill.getPaymentStatus() == PaymentStatus.PAID) {
            throw new BusinessValidationException("Paid bills cannot be cancelled.");
        }
        if (bill.getPaymentStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessValidationException("Bill is already cancelled.");
        }
        bill.setPaymentStatus(PaymentStatus.CANCELLED);
        billRepository.save(bill);
    }

    public long countPending() {
        return billRepository.countByPaymentStatus(PaymentStatus.PENDING);
    }

    public BigDecimal getTotalPaidRevenue() {
        return billRepository.sumTotalByPaymentStatus(PaymentStatus.PAID);
    }
}
