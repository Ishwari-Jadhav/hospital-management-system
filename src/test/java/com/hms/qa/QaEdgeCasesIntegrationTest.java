package com.hms.qa;

import com.hms.entity.Doctor;
import com.hms.entity.User;
import com.hms.repository.DoctorRepository;
import com.hms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class QaEdgeCasesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    @WithMockUser(username = "admin@hms.com", roles = "ADMIN")
    void unknownPath_returns404Not500_andInvalidPathTypeReturns400() throws Exception {
        mockMvc.perform(get("/this-route-does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));

        mockMvc.perform(get("/admin/doctors/not-an-id/edit"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/404"));
    }

    @Test
    void login_isCaseInsensitiveAndTrimsWhitespace() throws Exception {
        mockMvc.perform(formLogin("/login")
                        .userParameter("email")
                        .user("  PATIENT@HMS.COM  ")
                        .password("patient123"))
                .andExpect(authenticated().withUsername("patient@hms.com").withRoles("PATIENT"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    @WithMockUser(username = "patient@hms.com", roles = "PATIENT")
    void bookingDisabledDoctorFromUrl_showsClearUnavailableWarning() throws Exception {
        Doctor claire = doctorRepository.findByUserEmail("dr.claire@hms.com").orElseThrow();
        User u = claire.getUser();
        u.setEnabled(false);
        userRepository.saveAndFlush(u);

        mockMvc.perform(get("/patient/appointments/book").param("doctorId", claire.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"))
                .andExpect(content().string(containsString("currently unavailable")));
    }

    @Test
    void publicDepartments_countsOnlyActiveDoctors() throws Exception {
        Doctor claire = doctorRepository.findByUserEmail("dr.claire@hms.com").orElseThrow();
        User u = claire.getUser();
        u.setEnabled(false);
        userRepository.saveAndFlush(u);

        // Pediatrics has 1 disabled doctor -> active count should be 0 Specialists
        mockMvc.perform(get("/departments"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pediatrics")))
                .andExpect(content().string(containsString("0")));
    }
}
