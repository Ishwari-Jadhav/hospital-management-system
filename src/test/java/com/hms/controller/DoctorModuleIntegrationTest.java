package com.hms.controller;

import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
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
class DoctorModuleIntegrationTest {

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

    @Test
    @WithMockUser(username = "dr.sharma@hms.com", roles = "DOCTOR")
    void dashboardAndAppointments_loadStatsAndFilterCorrectly() throws Exception {
        Doctor sharma = doctorRepository.findByUserEmail("dr.sharma@hms.com").orElseThrow();
        Patient patient = patientRepository.findByUserEmail("patient@hms.com").orElseThrow();

        // Create an appointment for today assigned to Dr. Sharma
        Appointment todayAppt = new Appointment();
        todayAppt.setDoctor(sharma);
        todayAppt.setPatient(patient);
        todayAppt.setAppointmentDate(LocalDate.now());
        todayAppt.setAppointmentTime(LocalTime.of(10, 0));
        todayAppt.setStatus(AppointmentStatus.PENDING);
        todayAppt.setReason("Today cardiac follow-up");
        appointmentRepository.saveAndFlush(todayAppt);

        mockMvc.perform(get("/doctor/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/dashboard"))
                .andExpect(model().attribute("todaysCount", 1L))
                .andExpect(model().attribute("todaysAppointments", hasSize(1)));

        mockMvc.perform(get("/doctor/appointments")
                        .param("keyword", "cardiac")
                        .param("status", "PENDING")
                        .param("date", LocalDate.now().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("appointments", hasSize(1)));
    }

    @Test
    @WithMockUser(username = "dr.patel@hms.com", roles = "DOCTOR")
    void confirmAndCompleteConsultation_savesRecordAndAutoGeneratesBill() throws Exception {
        Doctor patel = doctorRepository.findByUserEmail("dr.patel@hms.com").orElseThrow();
        Appointment pendingAppt = appointmentRepository.findByDoctorIdWithDetails(patel.getId()).stream()
                .filter(a -> a.getStatus() == AppointmentStatus.PENDING)
                .findFirst().orElseThrow();

        // Confirm appointment
        mockMvc.perform(post("/doctor/appointments/" + pendingAppt.getId() + "/confirm").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(AppointmentStatus.CONFIRMED,
                appointmentRepository.findById(pendingAppt.getId()).orElseThrow().getStatus());

        // Record consultation diagnosis & prescription
        mockMvc.perform(post("/doctor/appointments/" + pendingAppt.getId() + "/record")
                        .with(csrf())
                        .param("diagnosis", "Mild patellar tendon strain")
                        .param("prescription", "Ice pack 15 mins twice daily; Ibuprofen 400mg PRN")
                        .param("doctorNotes", "Avoid high-impact running for 10 days"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(AppointmentStatus.COMPLETED,
                appointmentRepository.findById(pendingAppt.getId()).orElseThrow().getStatus());
        assertTrue(medicalRecordRepository.findByAppointmentId(pendingAppt.getId()).isPresent());
        assertTrue(billRepository.findByAppointmentId(pendingAppt.getId()).isPresent());
    }

    @Test
    @WithMockUser(username = "dr.sharma@hms.com", roles = "DOCTOR")
    void assignedPatientAndHistoryAndProfile_workForOwningDoctor() throws Exception {
        Patient patient = patientRepository.findByUserEmail("patient@hms.com").orElseThrow();
        MedicalRecord sharmaRecord = medicalRecordRepository.findByDoctorIdWithDetails(
                doctorRepository.findByUserEmail("dr.sharma@hms.com").orElseThrow().getId()).get(0);

        mockMvc.perform(get("/doctor/patients/" + patient.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/patient-details"))
                .andExpect(model().attribute("records", hasSize(1)));

        mockMvc.perform(get("/doctor/history"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/history"))
                .andExpect(model().attribute("records", hasSize(1)));

        mockMvc.perform(get("/doctor/records/" + sharmaRecord.getId() + "/print"))
                .andExpect(status().isOk())
                .andExpect(view().name("shared/prescription"));

        mockMvc.perform(post("/doctor/profile")
                        .with(csrf())
                        .param("fullName", "Dr. Aarav Sharma")
                        .param("phone", "+1-555-9001")
                        .param("availableDays", "Mon - Thu")
                        .param("availableTimeSlot", "08:30 AM - 02:30 PM"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("Mon - Thu",
                doctorRepository.findByUserEmail("dr.sharma@hms.com").orElseThrow().getAvailableDays());
    }

    @Test
    @WithMockUser(username = "dr.claire@hms.com", roles = "DOCTOR")
    void unassignedDoctor_cannotViewPatientDetailsOrAnotherDoctorsRecord() throws Exception {
        Patient patient = patientRepository.findByUserEmail("patient@hms.com").orElseThrow();
        MedicalRecord otherRecord = medicalRecordRepository.findAll().get(0);

        // Dr. Claire has zero appointments with John Carter -> 403 Forbidden
        mockMvc.perform(get("/doctor/patients/" + patient.getId()))
                .andExpect(status().isForbidden());

        // Dr. Claire cannot print another doctor's prescription -> 403 Forbidden
        mockMvc.perform(get("/doctor/records/" + otherRecord.getId() + "/print"))
                .andExpect(status().isForbidden());
    }
}
