package com.hms.controller;

import com.hms.dto.AppointmentDto;
import com.hms.dto.PatientProfileDto;
import com.hms.entity.Bill;
import com.hms.entity.MedicalRecord;
import com.hms.entity.Patient;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.Gender;
import com.hms.exception.BusinessValidationException;
import com.hms.repository.AppointmentRepository;
import com.hms.service.*;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patient")
public class PatientController {

    private final PatientService patientService;
    private final DepartmentService departmentService;
    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordService medicalRecordService;
    private final BillService billService;

    public PatientController(PatientService patientService,
                             DepartmentService departmentService,
                             DoctorService doctorService,
                             AppointmentService appointmentService,
                             AppointmentRepository appointmentRepository,
                             MedicalRecordService medicalRecordService,
                             BillService billService) {
        this.patientService = patientService;
        this.departmentService = departmentService;
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
        this.appointmentRepository = appointmentRepository;
        this.medicalRecordService = medicalRecordService;
        this.billService = billService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        Patient patient = patientService.findByEmail(auth.getName());
        model.addAttribute("patient", patient);
        model.addAttribute("pendingCount", appointmentRepository.countByPatientIdAndStatus(patient.getId(), AppointmentStatus.PENDING));
        model.addAttribute("confirmedCount", appointmentRepository.countByPatientIdAndStatus(patient.getId(), AppointmentStatus.CONFIRMED));
        model.addAttribute("completedCount", appointmentRepository.countByPatientIdAndStatus(patient.getId(), AppointmentStatus.COMPLETED));
        model.addAttribute("appointments", appointmentService.findByPatientEmail(auth.getName()));
        model.addAttribute("activePage", "dashboard");
        return "patient/dashboard";
    }

    @GetMapping("/appointments/book")
    public String showBookForm(@RequestParam(required = false) Long doctorId, Model model) {
        AppointmentDto dto = new AppointmentDto();
        if (doctorId != null) {
            var doctor = doctorService.findById(doctorId);
            if (doctor.getUser().isEnabled()) {
                dto.setDoctorId(doctor.getId());
                dto.setDepartmentId(doctor.getDepartment().getId());
                model.addAttribute("doctors", doctorService.findActiveByDepartment(doctor.getDepartment().getId()));
            } else {
                model.addAttribute("errorMessage",
                        "The selected doctor is currently unavailable. Please choose another specialist.");
                model.addAttribute("doctors", doctorService.findAllActive());
            }
        } else {
            model.addAttribute("doctors", doctorService.findAllActive());
        }
        model.addAttribute("appointmentForm", dto);
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("activePage", "book");
        return "patient/book-appointment";
    }

    @PostMapping("/appointments/book")
    public String bookAppointment(Authentication auth,
                                  @Valid @ModelAttribute("appointmentForm") AppointmentDto dto,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateBookingDropdowns(dto, model);
            model.addAttribute("activePage", "book");
            return "patient/book-appointment";
        }
        try {
            appointmentService.bookAppointment(auth.getName(), dto);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Appointment booked successfully! Status is currently PENDING.");
            return "redirect:/patient/appointments";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateBookingDropdowns(dto, model);
            model.addAttribute("activePage", "book");
            return "patient/book-appointment";
        }
    }

    private void populateBookingDropdowns(AppointmentDto dto, Model model) {
        model.addAttribute("departments", departmentService.findAll());
        if (dto.getDepartmentId() != null) {
            model.addAttribute("doctors", doctorService.findActiveByDepartment(dto.getDepartmentId()));
        } else {
            model.addAttribute("doctors", doctorService.findAllActive());
        }
    }

    @GetMapping("/appointments")
    public String listAppointments(@RequestParam(required = false) AppointmentStatus status,
                                   Authentication auth,
                                   Model model) {
        model.addAttribute("appointments", appointmentService.findByPatientEmailAndStatus(auth.getName(), status));
        model.addAttribute("statuses", AppointmentStatus.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("activePage", "appointments");
        return "patient/appointments";
    }
    

    @PostMapping("/appointments/{id}/cancel")
    public String cancelAppointment(@PathVariable Long id,
                                    Authentication auth,
                                    RedirectAttributes redirectAttributes) {
        try {
            appointmentService.cancelByPatient(id, auth.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Appointment cancelled.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/patient/appointments";
    }

    @GetMapping("/records")
    public String listMedicalRecords(Authentication auth, Model model) {
        model.addAttribute("records", medicalRecordService.findByPatientEmail(auth.getName()));
        model.addAttribute("activePage", "records");
        return "patient/medical-records";
    }

    @GetMapping("/records/{id}/print")
    public String printPrescription(@PathVariable Long id, Authentication auth, Model model) {
        MedicalRecord record = medicalRecordService.findByIdForPatient(id, auth.getName());
        model.addAttribute("record", record);
        model.addAttribute("backUrl", "/patient/records");
        return "shared/prescription";
    }

    @GetMapping("/bills")
    public String listBills(Authentication auth, Model model) {
        var bills = billService.findByPatientEmail(auth.getName());
        java.math.BigDecimal totalBilled = bills.stream()
                .map(Bill::getTotalAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal totalPaid = bills.stream()
                .filter(b -> b.getPaymentStatus() == com.hms.enums.PaymentStatus.PAID)
                .map(Bill::getTotalAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

        model.addAttribute("bills", bills);
        model.addAttribute("totalBilled", totalBilled);
        model.addAttribute("totalPaid", totalPaid);
        model.addAttribute("outstandingBalance", totalBilled.subtract(totalPaid));
        model.addAttribute("activePage", "bills");
        return "patient/bills";
    }

    @GetMapping("/bills/{id}/invoice")
    public String viewInvoice(@PathVariable Long id, Authentication auth, Model model) {
        Bill bill = billService.findByIdForPatient(id, auth.getName());
        model.addAttribute("bill", bill);
        model.addAttribute("backUrl", "/patient/bills");
        return "shared/invoice";
    }

    @GetMapping("/profile")
    public String profilePage(Authentication auth, Model model) {
        Patient patient = patientService.findByEmail(auth.getName());
        PatientProfileDto dto = new PatientProfileDto();
        dto.setFullName(patient.getUser().getFullName());
        dto.setPhone(patient.getUser().getPhone());
        dto.setDateOfBirth(patient.getDateOfBirth());
        dto.setGender(patient.getGender());
        dto.setBloodGroup(patient.getBloodGroup());
        dto.setAddress(patient.getAddress());
        dto.setEmergencyContact(patient.getEmergencyContact());

        model.addAttribute("patient", patient);
        model.addAttribute("profileForm", dto);
        model.addAttribute("genders", Gender.values());
        model.addAttribute("activePage", "profile");
        return "patient/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication auth,
                                @Valid @ModelAttribute("profileForm") PatientProfileDto dto,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        Patient patient = patientService.findByEmail(auth.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("patient", patient);
            model.addAttribute("genders", Gender.values());
            model.addAttribute("activePage", "profile");
            return "patient/profile";
        }
        patientService.updateOwnProfile(auth.getName(), dto);
        redirectAttributes.addFlashAttribute("successMessage", "Your profile has been updated.");
        return "redirect:/patient/profile";
    }
}
