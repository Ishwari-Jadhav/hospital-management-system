package com.hms.controller;

import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.Gender;
import com.hms.enums.PaymentStatus;
import com.hms.enums.Role;
import com.hms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class PatientModuleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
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
    private PasswordEncoder passwordEncoder;

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void dashboardAndDirectoriesAndApiLookup_workForPatient() throws Exception {
        mockMvc.perform(get("/patient/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("patient/dashboard"))
                .andExpect(model().attribute("pendingCount", 1L))
                .andExpect(model().attribute("completedCount", 2L))
                .andExpect(model().attributeExists("patient", "appointments"));

        Department cardiology = departmentRepository.findByNameIgnoreCase("Cardiology").orElseThrow();
        mockMvc.perform(get("/departments")).andExpect(status().isOk());
        mockMvc.perform(get("/doctors").param("departmentId", cardiology.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("doctors", hasSize(1)));

        mockMvc.perform(get("/api/doctors").param("departmentId", cardiology.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName", is("Dr. Aarav Sharma")));
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void bookAppointment_succeedsAndBlocksInvalidBookings() throws Exception {
        Doctor sharma = doctorRepository.findByUserEmail("dr.sharma@hms.com").orElseThrow();
        Doctor patel = doctorRepository.findByUserEmail("dr.patel@hms.com").orElseThrow();
        String futureDate = LocalDate.now().plusDays(5).toString();

        // 1. Valid booking
        mockMvc.perform(post("/patient/appointments/book")
                        .with(csrf())
                        .param("departmentId", sharma.getDepartment().getId().toString())
                        .param("doctorId", sharma.getId().toString())
                        .param("appointmentDate", futureDate)
                        .param("appointmentTime", "10:30")
                        .param("reason", "Follow-up blood pressure check"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/patient/appointments"))
                .andExpect(flash().attributeExists("successMessage"));

        // 2. Doctor double-booking rejected
        mockMvc.perform(post("/patient/appointments/book")
                        .with(csrf())
                        .param("departmentId", sharma.getDepartment().getId().toString())
                        .param("doctorId", sharma.getId().toString())
                        .param("appointmentDate", futureDate)
                        .param("appointmentTime", "10:30")
                        .param("reason", "Duplicate doctor slot attempt"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // 3. Patient self-double-booking at exact same date & time with another doctor rejected
        mockMvc.perform(post("/patient/appointments/book")
                        .with(csrf())
                        .param("departmentId", patel.getDepartment().getId().toString())
                        .param("doctorId", patel.getId().toString())
                        .param("appointmentDate", futureDate)
                        .param("appointmentTime", "10:30")
                        .param("reason", "Overlapping patient time slot"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // 4. Mismatched department/doctor rejected
        mockMvc.perform(post("/patient/appointments/book")
                        .with(csrf())
                        .param("departmentId", patel.getDepartment().getId().toString())
                        .param("doctorId", sharma.getId().toString())
                        .param("appointmentDate", LocalDate.now().plusDays(6).toString())
                        .param("appointmentTime", "11:00")
                        .param("reason", "Mismatched department test"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // 5. Past date rejected by Bean Validation
        mockMvc.perform(post("/patient/appointments/book")
                        .with(csrf())
                        .param("departmentId", sharma.getDepartment().getId().toString())
                        .param("doctorId", sharma.getId().toString())
                        .param("appointmentDate", LocalDate.now().minusDays(1).toString())
                        .param("appointmentTime", "11:00")
                        .param("reason", "Past date test"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "appointmentDate"));
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void appointmentHistoryFilterAndCancellation_enforceRules() throws Exception {
        Patient patient = patientRepository.findByUserEmail("patient@hms.com").orElseThrow();
        List<Appointment> pendingList = appointmentRepository.findByPatientIdAndStatusWithDetails(
                patient.getId(), AppointmentStatus.PENDING);
        assertEquals(1, pendingList.size());

        mockMvc.perform(get("/patient/appointments").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("appointments", hasSize(1)));

        // Cancel pending appointment succeeds
        Long pendingId = pendingList.get(0).getId();
        mockMvc.perform(post("/patient/appointments/" + pendingId + "/cancel").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals(AppointmentStatus.CANCELLED,
                appointmentRepository.findById(pendingId).orElseThrow().getStatus());

        // Attempt to cancel completed appointment fails with error message
        Appointment completed = appointmentRepository.findByPatientIdAndStatusWithDetails(
                patient.getId(), AppointmentStatus.COMPLETED).get(0);
        mockMvc.perform(post("/patient/appointments/" + completed.getId() + "/cancel").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertEquals(AppointmentStatus.COMPLETED,
                appointmentRepository.findById(completed.getId()).orElseThrow().getStatus());
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void recordsBillingPaymentStatusAndProfileUpdate_workForPatient() throws Exception {
        Patient patient = patientRepository.findByUserEmail("patient@hms.com").orElseThrow();

        // Medical records
        MedicalRecord record = medicalRecordRepository.findByPatientIdWithDetails(patient.getId()).get(0);
        mockMvc.perform(get("/patient/records"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("records", hasSize(2)));
        mockMvc.perform(get("/patient/records/" + record.getId() + "/print"))
                .andExpect(status().isOk())
                .andExpect(view().name("shared/prescription"));

        // Bills & payment summary (1 UNPAID $105.00, 1 PAID $82.00)
        mockMvc.perform(get("/patient/bills"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("bills", hasSize(2)))
                .andExpect(model().attribute("totalBilled", new BigDecimal("187.00")))
                .andExpect(model().attribute("totalPaid", new BigDecimal("82.00")))
                .andExpect(model().attribute("outstandingBalance", new BigDecimal("105.00")));

        Bill paidBill = billRepository.findByPatientIdWithDetails(patient.getId()).stream()
                .filter(b -> b.getPaymentStatus() == PaymentStatus.PAID)
                .findFirst().orElseThrow();

        mockMvc.perform(get("/patient/bills/" + paidBill.getId() + "/invoice"))
                .andExpect(status().isOk())
                .andExpect(view().name("shared/invoice"))
                .andExpect(content().string(containsString("TXN-DEMO-1001")));

        // Profile update
        mockMvc.perform(post("/patient/profile")
                        .with(csrf())
                        .param("fullName", "John Carter")
                        .param("phone", "+1-555-2026")
                        .param("gender", "MALE")
                        .param("bloodGroup", "O+")
                        .param("address", "99 Pine Street")
                        .param("emergencyContact", "+1-555-9991"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("99 Pine Street",
                patientRepository.findByUserEmail("patient@hms.com").orElseThrow().getAddress());
    }

    @Test
    @WithMockUser(username = "other.patient@hms.com", roles = "PATIENT")
    void otherPatient_cannotAccessPrivateRecordsOrBills() throws Exception {
        User otherUser = new User("Other Patient", "other.patient@hms.com",
                passwordEncoder.encode("pass123"), "+1-555-3333", Role.ROLE_PATIENT);
        Patient other = new Patient();
        other.setUser(otherUser);
        patientRepository.saveAndFlush(other);

        MedicalRecord privateRecord = medicalRecordRepository.findAll().get(0);
        Bill privateBill = billRepository.findAll().get(0);

        mockMvc.perform(get("/patient/records/" + privateRecord.getId() + "/print"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/patient/bills/" + privateBill.getId() + "/invoice"))
                .andExpect(status().isForbidden());
    }
}
