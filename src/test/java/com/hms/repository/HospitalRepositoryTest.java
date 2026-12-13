package com.hms.repository;

import com.hms.entity.*;
import com.hms.enums.*;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("dev")
class HospitalRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private PatientRepository patientRepository;
    @Autowired
    private AppointmentRepository appointmentRepository;
    @Autowired
    private MedicalRecordRepository medicalRecordRepository;
    @Autowired
    private BillRepository billRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void fullDomainGraph_persistsAndQueriesAllEightEntities() {
        Department dept = departmentRepository.save(new Department("Neurology", "Brain and nerve care"));

        User docUser = new User("Dr. Demo Test", "doc.test@hms.com", "hashed-pass", "555-1000", Role.ROLE_DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setUser(docUser);
        doctor.setDepartment(dept);
        doctor.setSpecialization("Neurologist");
        doctor.setQualification("MD, DM");
        doctor.setExperienceYears(7);
        doctor.setConsultationFee(new BigDecimal("95.00"));
        doctor.setAvailableDays("Mon - Fri");
        doctor.setAvailableTimeSlot("09:00 AM - 02:00 PM");
        doctor = doctorRepository.save(doctor);

        User patUser = new User("Alice Demo", "alice.test@hms.com", "hashed-pass", "555-2000", Role.ROLE_PATIENT);
        Patient patient = new Patient();
        patient.setUser(patUser);
        patient.setDateOfBirth(LocalDate.of(1998, 3, 20));
        patient.setGender(Gender.FEMALE);
        patient.setBloodGroup("A+");
        patient = patientRepository.save(patient);

        Appointment appt = new Appointment();
        appt.setDoctor(doctor);
        appt.setPatient(patient);
        appt.setAppointmentDate(LocalDate.now().plusDays(1));
        appt.setAppointmentTime(LocalTime.of(10, 0));
        appt.setStatus(AppointmentStatus.COMPLETED);
        appt.setReason("Demo headache consultation");
        appt = appointmentRepository.save(appt);

        MedicalRecord record = new MedicalRecord();
        record.setAppointment(appt);
        record.setDiagnosis("Tension headache");
        record.setPrescription("Rest and hydration");
        medicalRecordRepository.save(record);

        Bill bill = new Bill();
        bill.setAppointment(appt);
        bill.setConsultationFee(doctor.getConsultationFee());
        bill.setMedicineCharges(new BigDecimal("10.00"));
        bill.setOtherCharges(BigDecimal.ZERO);
        bill.recalculateTotal();
        bill.setPaymentStatus(PaymentStatus.PAID);
        bill = billRepository.save(bill);

        Payment payment = new Payment();
        payment.setBill(bill);
        payment.setAmount(bill.getTotalAmount());
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setTransactionReference("TXN-TEST-001");
        payment.setStatus(TransactionStatus.SUCCESS);
        paymentRepository.save(payment);

        entityManager.flush();
        entityManager.clear();

        assertTrue(userRepository.existsByEmail("doc.test@hms.com"));
        assertEquals(1, doctorRepository.findActiveByDepartmentId(dept.getId()).size());
        assertEquals(1, appointmentRepository.findByPatientIdAndStatusWithDetails(patient.getId(), AppointmentStatus.COMPLETED).size());
        assertTrue(medicalRecordRepository.findByAppointmentId(appt.getId()).isPresent());
        assertEquals(new BigDecimal("105.00"), billRepository.findByAppointmentId(appt.getId()).orElseThrow().getTotalAmount());
        List<Payment> payments = paymentRepository.findByBillIdOrderByPaidAtDesc(bill.getId());
        assertEquals(1, payments.size());
        assertEquals("TXN-TEST-001", payments.get(0).getTransactionReference());
    }

    @Test
    void duplicateEmail_isRejected() {
        userRepository.saveAndFlush(new User("User One", "dup@hms.com", "hashed", "555-0001", Role.ROLE_PATIENT));
        User duplicateUser = new User("User Two", "dup@hms.com", "hashed", "555-0002", Role.ROLE_PATIENT);
        assertThrows(DataIntegrityViolationException.class, () -> userRepository.saveAndFlush(duplicateUser));
    }

    @Test
    void duplicateDepartmentName_isRejected() {
        departmentRepository.saveAndFlush(new Department("Dermatology", "Skin care"));
        Department duplicateDept = new Department("Dermatology", "Duplicate");
        assertThrows(DataIntegrityViolationException.class, () -> departmentRepository.saveAndFlush(duplicateDept));
    }

    @Test
    void invalidEntityValues_triggerBeanValidation() {
        User badEmailUser = new User("Bad User", "not-an-email", "hashed", "555-0003", Role.ROLE_PATIENT);
        assertThrows(ConstraintViolationException.class, () -> {
            userRepository.save(badEmailUser);
            entityManager.flush();
        });
    }
}
