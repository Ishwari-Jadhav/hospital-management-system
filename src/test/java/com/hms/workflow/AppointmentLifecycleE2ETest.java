package com.hms.workflow;

import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.PaymentStatus;
import com.hms.enums.Role;
import com.hms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class AppointmentLifecycleE2ETest {

    @Autowired
    private MockMvc mockMvc;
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
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void fullAppointmentWorkflow_fromPatientLoginToCompletionAndPayment() throws Exception {
        Doctor doctor = doctorRepository.findByUserEmail("dr.sharma@hms.com").orElseThrow();
        String visitDate = LocalDate.now().plusDays(7).toString();
        String visitTime = "14:00";

        // 1. Patient logs in using real form login
        MvcResult patientLogin = mockMvc.perform(formLogin("/login")
                        .userParameter("email").user("patient@hms.com").password("patient123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession patientSession = (MockHttpSession) patientLogin.getRequest().getSession(false);
        assertNotNull(patientSession);

        mockMvc.perform(get("/dashboard").session(patientSession))
                .andExpect(redirectedUrl("/patient/dashboard"));

        // 2. Patient books an appointment
        mockMvc.perform(post("/patient/appointments/book").session(patientSession)
                        .with(csrf())
                        .param("departmentId", doctor.getDepartment().getId().toString())
                        .param("doctorId", doctor.getId().toString())
                        .param("appointmentDate", visitDate)
                        .param("appointmentTime", visitTime)
                        .param("reason", "E2E full workflow cardiology consultation"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/patient/appointments"))
                .andExpect(flash().attributeExists("successMessage"));

        Appointment booked = appointmentRepository.findAll().stream()
                .filter(a -> "E2E full workflow cardiology consultation".equals(a.getReason()))
                .findFirst().orElseThrow();
        assertEquals(AppointmentStatus.PENDING, booked.getStatus());

        // 3. Booked-slots API reflects the newly reserved slot
        mockMvc.perform(get("/api/doctors/" + doctor.getId() + "/booked-slots")
                        .session(patientSession)
                        .param("date", visitDate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("14:00")));

        // 4. Another patient attempting to book the same slot is rejected
        User secondUser = new User("Second Patient", "second@hms.com",
                passwordEncoder.encode("pass123"), "+1-555-7000", Role.ROLE_PATIENT);
        Patient secondPatient = new Patient();
        secondPatient.setUser(secondUser);
        patientRepository.saveAndFlush(secondPatient);

        MvcResult secondLogin = mockMvc.perform(formLogin("/login")
                        .userParameter("email").user("second@hms.com").password("pass123"))
                .andReturn();
        MockHttpSession secondSession = (MockHttpSession) secondLogin.getRequest().getSession(false);

        mockMvc.perform(post("/patient/appointments/book").session(secondSession)
                        .with(csrf())
                        .param("departmentId", doctor.getDepartment().getId().toString())
                        .param("doctorId", doctor.getId().toString())
                        .param("appointmentDate", visitDate)
                        .param("appointmentTime", visitTime)
                        .param("reason", "Conflicting slot attempt"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"));

        // 5. Admin logs in, views appointment, and confirms it (PENDING -> CONFIRMED)
        MvcResult adminLogin = mockMvc.perform(formLogin("/login")
                        .userParameter("email").user("admin@hms.com").password("admin123"))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);

        mockMvc.perform(get("/admin/appointments").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("E2E full workflow cardiology consultation")));

        mockMvc.perform(post("/admin/appointments/" + booked.getId() + "/status").session(adminSession)
                        .with(csrf())
                        .param("status", "CONFIRMED"))
                .andExpect(status().is3xxRedirection());
        assertEquals(AppointmentStatus.CONFIRMED,
                appointmentRepository.findById(booked.getId()).orElseThrow().getStatus());

        // 6. Doctor logs in, sees appointment, and completes consultation with diagnosis & Rx
        MvcResult doctorLogin = mockMvc.perform(formLogin("/login")
                        .userParameter("email").user("dr.sharma@hms.com").password("doctor123"))
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();
        MockHttpSession doctorSession = (MockHttpSession) doctorLogin.getRequest().getSession(false);

        mockMvc.perform(post("/doctor/appointments/" + booked.getId() + "/record").session(doctorSession)
                        .with(csrf())
                        .param("diagnosis", "Normal sinus rhythm")
                        .param("prescription", "Continue daily walking 30 mins")
                        .param("doctorNotes", "Annual follow-up"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/appointments"));

        assertEquals(AppointmentStatus.COMPLETED,
                appointmentRepository.findById(booked.getId()).orElseThrow().getStatus());

        MedicalRecord savedRecord = medicalRecordRepository.findByAppointmentId(booked.getId()).orElseThrow();
        Bill generatedBill = billRepository.findByAppointmentId(booked.getId()).orElseThrow();
        assertEquals(PaymentStatus.PENDING, generatedBill.getPaymentStatus());

        // 7. Patient views completed status, prescription, and pending invoice
        mockMvc.perform(get("/patient/appointments").session(patientSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("COMPLETED")));

        mockMvc.perform(get("/patient/records/" + savedRecord.getId() + "/print").session(patientSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Normal sinus rhythm")));

        mockMvc.perform(get("/patient/bills/" + generatedBill.getId() + "/invoice").session(patientSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PENDING")));

        // 8. Admin marks bill as PAID and Payment row is recorded
        mockMvc.perform(post("/admin/bills/" + generatedBill.getId() + "/pay").session(adminSession)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEquals(PaymentStatus.PAID,
                billRepository.findById(generatedBill.getId()).orElseThrow().getPaymentStatus());
        assertEquals(1, paymentRepository.findByBillIdOrderByPaidAtDesc(generatedBill.getId()).size());
    }
}
