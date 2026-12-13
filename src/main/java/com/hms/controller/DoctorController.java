package com.hms.controller;

import com.hms.dto.DoctorProfileDto;
import com.hms.dto.MedicalRecordDto;
import com.hms.entity.Appointment;
import com.hms.entity.Doctor;
import com.hms.entity.MedicalRecord;
import com.hms.entity.Patient;
import com.hms.enums.AppointmentStatus;
import com.hms.exception.BusinessValidationException;
import com.hms.repository.AppointmentRepository;
import com.hms.service.AppointmentService;
import com.hms.service.DoctorService;
import com.hms.service.MedicalRecordService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;

@Controller
@RequestMapping("/doctor")
public class DoctorController {

    private static final int PAGE_SIZE = 8;

    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordService medicalRecordService;

    public DoctorController(DoctorService doctorService,
                            AppointmentService appointmentService,
                            AppointmentRepository appointmentRepository,
                            MedicalRecordService medicalRecordService) {
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
        this.appointmentRepository = appointmentRepository;
        this.medicalRecordService = medicalRecordService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        Doctor doctor = doctorService.findByEmail(auth.getName());
        LocalDate today = LocalDate.now();

        model.addAttribute("doctor", doctor);
        model.addAttribute("todaysCount", appointmentRepository.countByDoctorIdAndAppointmentDate(doctor.getId(), today));
        model.addAttribute("pendingCount", appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.PENDING));
        model.addAttribute("confirmedCount", appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.CONFIRMED));
        model.addAttribute("completedCount", appointmentRepository.countByDoctorIdAndStatus(doctor.getId(), AppointmentStatus.COMPLETED));
        model.addAttribute("todaysAppointments", appointmentService.findTodaysAppointmentsForDoctor(auth.getName()));
        model.addAttribute("appointments", appointmentService.searchDoctorAppointmentsPaged(auth.getName(), "", null, null, 0, 5).getContent());
        model.addAttribute("activePage", "dashboard");
        return "doctor/dashboard";
    }

    @GetMapping("/appointments")
    public String appointments(@RequestParam(required = false) String keyword,
                               @RequestParam(required = false) AppointmentStatus status,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(defaultValue = "0") int page,
                               Authentication auth,
                               Model model) {
        Page<Appointment> appointmentPage = appointmentService.searchDoctorAppointmentsPaged(
                auth.getName(), keyword, status, date, page, PAGE_SIZE);
        model.addAttribute("appointmentPage", appointmentPage);
        model.addAttribute("appointments", appointmentPage.getContent());
        model.addAttribute("statuses", AppointmentStatus.values());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedDate", date);
        model.addAttribute("activePage", "appointments");
        return "doctor/appointments";
    }

    @PostMapping("/appointments/{id}/confirm")
    public String confirmAppointment(@PathVariable Long id,
                                     Authentication auth,
                                     RedirectAttributes redirectAttributes) {
        try {
            appointmentService.confirmByDoctor(id, auth.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Appointment confirmed.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/doctor/appointments";
    }

    @PostMapping("/appointments/{id}/cancel")
    public String cancelAppointment(@PathVariable Long id,
                                    Authentication auth,
                                    RedirectAttributes redirectAttributes) {
        try {
            appointmentService.cancelByDoctor(id, auth.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Appointment cancelled.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/doctor/appointments";
    }

    @GetMapping("/appointments/{id}/record")
    public String showMedicalRecordForm(@PathVariable Long id, Authentication auth, Model model) {
        Appointment appointment = appointmentService.findByIdForDoctor(id, auth.getName());
        MedicalRecordDto dto = new MedicalRecordDto();
        dto.setAppointmentId(appointment.getId());
        if (appointment.getMedicalRecord() != null) {
            dto.setDiagnosis(appointment.getMedicalRecord().getDiagnosis());
            dto.setPrescription(appointment.getMedicalRecord().getPrescription());
            dto.setDoctorNotes(appointment.getMedicalRecord().getDoctorNotes());
        }
        model.addAttribute("appointment", appointment);
        model.addAttribute("recordForm", dto);
        model.addAttribute("activePage", "appointments");
        return "doctor/record-form";
    }

    @PostMapping("/appointments/{id}/record")
    public String saveMedicalRecord(@PathVariable Long id,
                                    Authentication auth,
                                    @Valid @ModelAttribute("recordForm") MedicalRecordDto dto,
                                    BindingResult bindingResult,
                                    Model model,
                                    RedirectAttributes redirectAttributes) {
        Appointment appointment = appointmentService.findByIdForDoctor(id, auth.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("appointment", appointment);
            model.addAttribute("activePage", "appointments");
            return "doctor/record-form";
        }
        try {
            appointmentService.completeWithMedicalRecord(id, auth.getName(), dto);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Consultation completed, prescription saved, and invoice generated.");
            return "redirect:/doctor/appointments";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("appointment", appointment);
            model.addAttribute("activePage", "appointments");
            return "doctor/record-form";
        }
    }

    @GetMapping("/patients/{patientId}")
    public String viewAssignedPatient(@PathVariable Long patientId, Authentication auth, Model model) {
        Patient patient = doctorService.getAssignedPatientForDoctor(auth.getName(), patientId);
        model.addAttribute("patient", patient);
        model.addAttribute("records", medicalRecordService.findByDoctorEmailAndPatientId(auth.getName(), patientId));
        model.addAttribute("activePage", "appointments");
        return "doctor/patient-details";
    }

    @GetMapping("/history")
    public String consultationHistory(Authentication auth, Model model) {
        model.addAttribute("records", medicalRecordService.findByDoctorEmail(auth.getName()));
        model.addAttribute("activePage", "history");
        return "doctor/history";
    }

    @GetMapping("/records/{id}/print")
    public String printPrescription(@PathVariable Long id, Authentication auth, Model model) {
        MedicalRecord record = medicalRecordService.findByIdForDoctor(id, auth.getName());
        model.addAttribute("record", record);
        model.addAttribute("backUrl", "/doctor/history");
        return "shared/prescription";
    }

    @GetMapping("/profile")
    public String profilePage(Authentication auth, Model model) {
        Doctor doctor = doctorService.findByEmail(auth.getName());
        DoctorProfileDto dto = new DoctorProfileDto();
        dto.setFullName(doctor.getUser().getFullName());
        dto.setPhone(doctor.getUser().getPhone());
        dto.setAvailableDays(doctor.getAvailableDays());
        dto.setAvailableTimeSlot(doctor.getAvailableTimeSlot());

        model.addAttribute("doctor", doctor);
        model.addAttribute("profileForm", dto);
        model.addAttribute("activePage", "profile");
        return "doctor/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication auth,
                                @Valid @ModelAttribute("profileForm") DoctorProfileDto dto,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        Doctor doctor = doctorService.findByEmail(auth.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("doctor", doctor);
            model.addAttribute("activePage", "profile");
            return "doctor/profile";
        }
        doctorService.updateOwnProfile(auth.getName(), dto);
        redirectAttributes.addFlashAttribute("successMessage", "Profile and schedule updated successfully.");
        return "redirect:/doctor/profile";
    }
}
