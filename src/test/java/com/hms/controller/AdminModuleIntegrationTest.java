package com.hms.controller;

import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.PaymentStatus;
import com.hms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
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
@WithMockUser(username = "admin@hms.com", roles = "ADMIN")
class AdminModuleIntegrationTest {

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
    private BillRepository billRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void dashboard_loadsRealDatabaseStatistics() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attribute("doctorCount", 3L))
                .andExpect(model().attribute("patientCount", 1L))
                .andExpect(model().attribute("appointmentCount", 3L))
                .andExpect(model().attributeExists("todaysAppointmentsCount", "pendingCount",
                        "confirmedCount", "completedCount", "cancelledCount", "unpaidBillsCount", "totalRevenue"));
    }

    @Test
    void departmentCrud_createUpdateSearchAndDeleteFlow() throws Exception {
        // Create
        mockMvc.perform(post("/admin/departments")
                        .with(csrf())
                        .param("name", "Neurology")
                        .param("description", "Brain and nervous system care"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        Department created = departmentRepository.findByNameIgnoreCase("Neurology").orElseThrow();

        // Search & Paginate
        mockMvc.perform(get("/admin/departments").param("keyword", "Neuro").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("departments", hasSize(1)));

        // Update
        mockMvc.perform(post("/admin/departments/" + created.getId() + "/update")
                        .with(csrf())
                        .param("name", "Clinical Neurology")
                        .param("description", "Updated description"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("Clinical Neurology", departmentRepository.findById(created.getId()).orElseThrow().getName());

        // Delete empty department succeeds
        mockMvc.perform(post("/admin/departments/" + created.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertFalse(departmentRepository.existsById(created.getId()));

        // Delete department with doctors is blocked
        Department cardiology = departmentRepository.findByNameIgnoreCase("Cardiology").orElseThrow();
        mockMvc.perform(post("/admin/departments/" + cardiology.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertTrue(departmentRepository.existsById(cardiology.getId()));
    }

    @Test
    void patientCrud_createSearchEditAndDeleteFlow() throws Exception {
        // Create
        mockMvc.perform(post("/admin/patients/new")
                        .with(csrf())
                        .param("fullName", "Elena Rostova")
                        .param("email", "elena@hms.com")
                        .param("password", "pass123")
                        .param("phone", "+1-555-7777")
                        .param("gender", "FEMALE")
                        .param("bloodGroup", "AB+")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        Patient created = patientRepository.findByUserEmail("elena@hms.com").orElseThrow();

        // Search
        mockMvc.perform(get("/admin/patients").param("keyword", "Elena"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("patients", hasSize(1)));

        // Edit
        mockMvc.perform(post("/admin/patients/" + created.getId() + "/edit")
                        .with(csrf())
                        .param("fullName", "Elena M. Rostova")
                        .param("email", "elena@hms.com")
                        .param("phone", "+1-555-7778")
                        .param("bloodGroup", "AB+")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("Elena M. Rostova", patientRepository.findById(created.getId()).orElseThrow().getUser().getFullName());

        // Delete (no appointments yet)
        mockMvc.perform(post("/admin/patients/" + created.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertFalse(patientRepository.existsById(created.getId()));
    }

    @Test
    void doctorCrud_createSearchEditToggleAndDeleteGuard() throws Exception {
        Department pediatrics = departmentRepository.findByNameIgnoreCase("Pediatrics").orElseThrow();

        // Create new doctor
        mockMvc.perform(post("/admin/doctors/new")
                        .with(csrf())
                        .param("fullName", "Dr. Lucas Reed")
                        .param("email", "dr.reed@hms.com")
                        .param("password", "docpass123")
                        .param("phone", "+1-555-4444")
                        .param("departmentId", pediatrics.getId().toString())
                        .param("specialization", "Child Wellness")
                        .param("qualification", "MD")
                        .param("experienceYears", "5")
                        .param("consultationFee", "65.00")
                        .param("availableDays", "Mon - Wed")
                        .param("availableTimeSlot", "10:00 AM - 02:00 PM")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        Doctor created = doctorRepository.findByUserEmail("dr.reed@hms.com").orElseThrow();

        // Filter by keyword & department
        mockMvc.perform(get("/admin/doctors")
                        .param("keyword", "Lucas")
                        .param("departmentId", pediatrics.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("doctors", hasSize(1)));

        // Toggle status
        mockMvc.perform(post("/admin/doctors/" + created.getId() + "/toggle").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertFalse(doctorRepository.findById(created.getId()).orElseThrow().getUser().isEnabled());

        // Delete doctor without appointments succeeds
        mockMvc.perform(post("/admin/doctors/" + created.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertFalse(doctorRepository.existsById(created.getId()));
    }

    @Test
    void appointmentsAndBilling_filterStatusUpdateAndMarkPaid() throws Exception {
        // Filter appointments by PENDING
        mockMvc.perform(get("/admin/appointments").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("appointments", hasSize(1)));

        Appointment pending = appointmentRepository.findAll().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.PENDING)
                .findFirst().orElseThrow();

        // Confirm pending appointment
        mockMvc.perform(post("/admin/appointments/" + pending.getId() + "/status")
                        .with(csrf())
                        .param("status", "CONFIRMED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals(AppointmentStatus.CONFIRMED, appointmentRepository.findById(pending.getId()).orElseThrow().getStatus());

        // Mark pending bill as paid and verify Payment row created
        Bill pendingBill = billRepository.findAll().stream()
                .filter(b -> b.getPaymentStatus() == PaymentStatus.PENDING)
                .findFirst().orElseThrow();

        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/pay").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(PaymentStatus.PAID, billRepository.findById(pendingBill.getId()).orElseThrow().getPaymentStatus());
        assertEquals(1, paymentRepository.findByBillIdOrderByPaidAtDesc(pendingBill.getId()).size());
    }
}
