package com.hms.security;

import com.hms.entity.*;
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
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class SecurityAndAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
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
    void publicPages_areAccessibleWithoutLogin() throws Exception {
        for (String url : List.of("/", "/about", "/departments", "/doctors", "/test", "/login", "/register")) {
            mockMvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @Test
    void protectedRoutes_redirectUnauthenticatedUsersToLogin() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/doctor/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/patient/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void patientRegistration_hashesPasswordWithBCryptAndRejectsInvalidInput() throws Exception {
        // Invalid submission stays on registration page with field errors
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "A")
                        .param("email", "bad-email")
                        .param("password", "123")
                        .param("phone", "invalid!"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeHasFieldErrors("patient", "fullName", "email", "password", "phone"));

        // Valid registration persists user with BCrypt hash
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Jane Doe")
                        .param("email", "jane.doe@hms.com")
                        .param("password", "secret123")
                        .param("phone", "+1-555-8888")
                        .param("dateOfBirth", "1998-06-15")
                        .param("gender", "FEMALE")
                        .param("bloodGroup", "B+"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        User saved = userRepository.findByEmail("jane.doe@hms.com").orElseThrow();
        assertEquals(Role.ROLE_PATIENT, saved.getRole());
        assertNotEquals("secret123", saved.getPassword());
        assertTrue(passwordEncoder.matches("secret123", saved.getPassword()));
    }

    @Test
    void login_validAndInvalidAndDisabledScenarios() throws Exception {
        // Valid Admin login
        mockMvc.perform(formLogin("/login").userParameter("email").user("admin@hms.com").password("admin123"))
                .andExpect(authenticated().withUsername("admin@hms.com").withRoles("ADMIN"))
                .andExpect(redirectedUrl("/dashboard"));

        // Valid Doctor login
        mockMvc.perform(formLogin("/login").userParameter("email").user("dr.sharma@hms.com").password("doctor123"))
                .andExpect(authenticated().withUsername("dr.sharma@hms.com").withRoles("DOCTOR"))
                .andExpect(redirectedUrl("/dashboard"));

        // Valid Patient login
        mockMvc.perform(formLogin("/login").userParameter("email").user("patient@hms.com").password("patient123"))
                .andExpect(authenticated().withUsername("patient@hms.com").withRoles("PATIENT"))
                .andExpect(redirectedUrl("/dashboard"));

        // Wrong password
        mockMvc.perform(formLogin("/login").userParameter("email").user("patient@hms.com").password("wrongpass"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error=true"));

        // Disabled account shows specific disabled notice
        User docUser = userRepository.findByEmail("dr.claire@hms.com").orElseThrow();
        docUser.setEnabled(false);
        userRepository.saveAndFlush(docUser);

        mockMvc.perform(formLogin("/login").userParameter("email").user("dr.claire@hms.com").password("doctor123"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?disabled=true"));
    }

    @Test
    @WithMockUser(username = "admin@hms.com", roles = "ADMIN")
    void adminRole_redirectsCorrectlyAndCannotAccessDoctorOrPatientRoutes() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(redirectedUrl("/admin/dashboard"));
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/doctor/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/patient/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "dr.sharma@hms.com", roles = "DOCTOR")
    void doctorRole_redirectsCorrectlyAndCannotAccessAdminOrPatientRoutes() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(redirectedUrl("/doctor/dashboard"));
        mockMvc.perform(get("/doctor/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/patient/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void patientRole_redirectsCorrectlyAndCannotAccessAdminOrDoctorRoutes() throws Exception {
        mockMvc.perform(get("/dashboard")).andExpect(redirectedUrl("/patient/dashboard"));
        mockMvc.perform(get("/patient/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/doctor/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "intruder.patient@hms.com", roles = "PATIENT")
    void patient_cannotAccessAnotherPatientsRecordsBillsOrAppointments() throws Exception {
        // Seed a second patient so auth.getName() resolves if needed
        User intruderUser = new User("Intruder", "intruder.patient@hms.com", passwordEncoder.encode("pass123"), "555-9999", Role.ROLE_PATIENT);
        Patient intruder = new Patient();
        intruder.setUser(intruderUser);
        patientRepository.saveAndFlush(intruder);

        MedicalRecord seededRecord = medicalRecordRepository.findAll().get(0);
        Bill seededBill = billRepository.findAll().get(0);
        Appointment seededAppt = appointmentRepository.findAll().get(0);

        mockMvc.perform(get("/patient/records/" + seededRecord.getId() + "/print"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/patient/bills/" + seededBill.getId() + "/invoice"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/patient/appointments/" + seededAppt.getId() + "/cancel").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "dr.claire@hms.com", roles = "DOCTOR")
    void doctor_cannotAccessAnotherDoctorsAppointment() throws Exception {
        // Seeded appointments belong to dr.sharma@hms.com and dr.patel@hms.com, not dr.claire@hms.com
        Appointment otherDoctorsAppt = appointmentRepository.findAll().get(0);

        mockMvc.perform(get("/doctor/appointments/" + otherDoctorsAppt.getId() + "/record"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void logout_invalidatesSessionAndRequiresCsrf() throws Exception {
        mockMvc.perform(post("/logout"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout=true"))
                .andExpect(unauthenticated());
    }
}
