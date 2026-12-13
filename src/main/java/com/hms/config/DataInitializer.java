package com.hms.config;

import com.hms.entity.*;
import com.hms.enums.*;
import com.hms.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final BillRepository billRepository;
    private final PaymentRepository paymentRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           DepartmentRepository departmentRepository,
                           DoctorRepository doctorRepository,
                           PatientRepository patientRepository,
                           AppointmentRepository appointmentRepository,
                           MedicalRecordRepository medicalRecordRepository,
                           BillRepository billRepository,
                           PaymentRepository paymentRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.billRepository = billRepository;
        this.paymentRepository = paymentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        // 1. Default Admin
        User admin = new User(
                "System Administrator",
                "admin@hms.com",
                passwordEncoder.encode("admin123"),
                "+1-555-0100",
                Role.ROLE_ADMIN
        );
        userRepository.save(admin);

        // 2. Sample Departments
        Department cardiology = departmentRepository.save(
                new Department("Cardiology", "Diagnosis and treatment of heart and cardiovascular conditions."));
        Department orthopedics = departmentRepository.save(
                new Department("Orthopedics", "Bone, joint, ligament, and musculoskeletal care."));
        Department pediatrics = departmentRepository.save(
                new Department("Pediatrics", "Comprehensive healthcare for infants, children, and adolescents."));
        departmentRepository.save(
                new Department("General Medicine", "Primary care, preventive checkups, and internal medicine."));

        // 3. Sample Doctors
        Doctor doc1 = createDoctor(
                "Dr. Aarav Sharma", "dr.sharma@hms.com", "doctor123", "+1-555-0101",
                cardiology, "Interventional Cardiologist", "MD, DM (Cardiology)", 12,
                new BigDecimal("80.00"), "Mon - Fri", "09:00 AM - 03:00 PM"
        );
        Doctor doc2 = createDoctor(
                "Dr. Priya Patel", "dr.patel@hms.com", "doctor123", "+1-555-0102",
                orthopedics, "Orthopedic Surgeon", "MS (Ortho)", 9,
                new BigDecimal("70.00"), "Mon - Sat", "10:00 AM - 04:00 PM"
        );
        createDoctor(
                "Dr. Claire Bennett", "dr.claire@hms.com", "doctor123", "+1-555-0103",
                pediatrics, "Pediatric Specialist", "MD (Pediatrics)", 8,
                new BigDecimal("60.00"), "Tue - Sat", "09:30 AM - 02:30 PM"
        );

        // 4. Sample Patient
        User patientUser = new User(
                "John Carter",
                "patient@hms.com",
                passwordEncoder.encode("patient123"),
                "+1-555-0200",
                Role.ROLE_PATIENT
        );
        Patient patient = new Patient();
        patient.setUser(patientUser);
        patient.setDateOfBirth(LocalDate.of(1996, 5, 14));
        patient.setGender(Gender.MALE);
        patient.setBloodGroup("O+");
        patient.setAddress("42 Oakwood Avenue, Springfield");
        patient.setEmergencyContact("+1-555-0299");
        patient = patientRepository.save(patient);

        // 5. Sample Completed Appointment + Medical Record + Bill
        Appointment completedAppt = new Appointment();
        completedAppt.setPatient(patient);
        completedAppt.setDoctor(doc1);
        completedAppt.setAppointmentDate(LocalDate.now().minusDays(2));
        completedAppt.setAppointmentTime(LocalTime.of(10, 30));
        completedAppt.setStatus(AppointmentStatus.COMPLETED);
        completedAppt.setReason("Routine cardiac checkup and mild chest tightness.");
        completedAppt = appointmentRepository.save(completedAppt);

        MedicalRecord record = new MedicalRecord();
        record.setAppointment(completedAppt);
        record.setDiagnosis("Mild acid reflux; normal ECG and blood pressure.");
        record.setPrescription("Omeprazole 20mg once daily before breakfast for 14 days.");
        record.setDoctorNotes("Advise balanced diet and follow-up in 4 weeks if symptoms persist.");
        medicalRecordRepository.save(record);

        Bill bill = new Bill();
        bill.setAppointment(completedAppt);
        bill.setConsultationFee(doc1.getConsultationFee());
        bill.setMedicineCharges(new BigDecimal("15.00"));
        bill.setOtherCharges(BigDecimal.ZERO);
        bill.getItems().add(new BillItem(bill, "12-Lead ECG Screening", 1, new BigDecimal("10.00")));
        bill.recalculateTotal();
        bill.setPaymentStatus(PaymentStatus.PENDING);
        billRepository.save(bill);

        // 6. Sample Pending Appointment
        Appointment upcomingAppt = new Appointment();
        upcomingAppt.setPatient(patient);
        upcomingAppt.setDoctor(doc2);
        upcomingAppt.setAppointmentDate(LocalDate.now().plusDays(2));
        upcomingAppt.setAppointmentTime(LocalTime.of(11, 0));
        upcomingAppt.setStatus(AppointmentStatus.PENDING);
        upcomingAppt.setReason("Follow-up on knee sprain from jogging.");
        appointmentRepository.save(upcomingAppt);

        // 7. Sample Paid Historical Appointment + Payment Record (Demo Data)
        Appointment paidAppt = new Appointment();
        paidAppt.setPatient(patient);
        paidAppt.setDoctor(doc2);
        paidAppt.setAppointmentDate(LocalDate.now().minusDays(10));
        paidAppt.setAppointmentTime(LocalTime.of(14, 0));
        paidAppt.setStatus(AppointmentStatus.COMPLETED);
        paidAppt.setReason("Annual physical and posture assessment.");
        paidAppt = appointmentRepository.save(paidAppt);

        MedicalRecord paidRecord = new MedicalRecord();
        paidRecord.setAppointment(paidAppt);
        paidRecord.setDiagnosis("Healthy musculoskeletal exam; minor vitamin D insufficiency.");
        paidRecord.setPrescription("Vitamin D3 1000 IU daily after lunch for 30 days.");
        paidRecord.setDoctorNotes("Continue daily stretching routine.");
        medicalRecordRepository.save(paidRecord);

        Bill paidBill = new Bill();
        paidBill.setAppointment(paidAppt);
        paidBill.setConsultationFee(doc2.getConsultationFee());
        paidBill.setMedicineCharges(new BigDecimal("12.00"));
        paidBill.setOtherCharges(BigDecimal.ZERO);
        paidBill.recalculateTotal();
        paidBill.setPaymentStatus(PaymentStatus.PAID);
        paidBill.setPaidAt(java.time.LocalDateTime.now().minusDays(9));
        paidBill = billRepository.save(paidBill);

        Payment demoPayment = new Payment();
        demoPayment.setBill(paidBill);
        demoPayment.setAmount(paidBill.getTotalAmount());
        demoPayment.setPaymentMethod(PaymentMethod.CARD);
        demoPayment.setTransactionReference("TXN-DEMO-1001");
        demoPayment.setStatus(TransactionStatus.SUCCESS);
        demoPayment.setRemarks("Demo card settlement");
        demoPayment.setPaidAt(paidBill.getPaidAt());
        paymentRepository.save(demoPayment);
    }

    private Doctor createDoctor(String fullName, String email, String rawPassword, String phone,
                                Department department, String specialization, String qualification,
                                int experienceYears, BigDecimal fee, String days, String slot) {
        User user = new User(fullName, email, passwordEncoder.encode(rawPassword), phone, Role.ROLE_DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setDepartment(department);
        doctor.setSpecialization(specialization);
        doctor.setQualification(qualification);
        doctor.setExperienceYears(experienceYears);
        doctor.setConsultationFee(fee);
        doctor.setAvailableDays(days);
        doctor.setAvailableTimeSlot(slot);
        return doctorRepository.save(doctor);
    }
}
