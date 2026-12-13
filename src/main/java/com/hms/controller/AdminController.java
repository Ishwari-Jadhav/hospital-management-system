package com.hms.controller;

import com.hms.dto.*;
import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.Gender;
import com.hms.enums.PaymentMethod;
import com.hms.enums.PaymentStatus;
import com.hms.exception.BusinessValidationException;
import com.hms.repository.AppointmentRepository;
import com.hms.service.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private static final int PAGE_SIZE = 8;

    private final DepartmentService departmentService;
    private final DoctorService doctorService;
    private final PatientService patientService;
    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final BillService billService;

    public AdminController(DepartmentService departmentService,
                           DoctorService doctorService,
                           PatientService patientService,
                           AppointmentService appointmentService,
                           AppointmentRepository appointmentRepository,
                           BillService billService) {
        this.departmentService = departmentService;
        this.doctorService = doctorService;
        this.patientService = patientService;
        this.appointmentService = appointmentService;
        this.appointmentRepository = appointmentRepository;
        this.billService = billService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        long totalAppointments = appointmentRepository.count();
        long pendingCount = appointmentRepository.countByStatus(AppointmentStatus.PENDING);
        long confirmedCount = appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED);
        long completedCount = appointmentRepository.countByStatus(AppointmentStatus.COMPLETED);
        long cancelledCount = appointmentRepository.countByStatus(AppointmentStatus.CANCELLED);

        model.addAttribute("doctorCount", doctorService.countAll());
        model.addAttribute("patientCount", patientService.countAll());
        model.addAttribute("appointmentCount", totalAppointments);
        model.addAttribute("todaysAppointmentsCount", appointmentRepository.countByAppointmentDate(LocalDate.now()));
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("confirmedCount", confirmedCount);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("cancelledCount", cancelledCount);
        model.addAttribute("unpaidBillsCount", billService.countPending());
        model.addAttribute("totalRevenue", billService.getTotalPaidRevenue());
        model.addAttribute("recentAppointments", appointmentService.searchPaged("", null, null, 0, 5).getContent());
        model.addAttribute("activePage", "dashboard");
        return "admin/dashboard";
    }

    // --- Departments ---

    @GetMapping("/departments")
    public String listDepartments(@RequestParam(required = false) String keyword,
                                  @RequestParam(defaultValue = "0") int page,
                                  Model model) {
        Page<Department> departmentPage = departmentService.searchPaged(keyword, page, PAGE_SIZE);
        model.addAttribute("departmentPage", departmentPage);
        model.addAttribute("departments", departmentPage.getContent());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        if (!model.containsAttribute("departmentForm")) {
            model.addAttribute("departmentForm", new DepartmentDto());
        }
        model.addAttribute("activePage", "departments");
        return "admin/departments";
    }

    @PostMapping("/departments")
    public String createDepartment(@Valid @ModelAttribute("departmentForm") DepartmentDto dto,
                                   BindingResult bindingResult,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            Page<Department> departmentPage = departmentService.searchPaged("", 0, PAGE_SIZE);
            model.addAttribute("departmentPage", departmentPage);
            model.addAttribute("departments", departmentPage.getContent());
            model.addAttribute("keyword", "");
            model.addAttribute("activePage", "departments");
            return "admin/departments";
        }
        try {
            departmentService.create(dto);
            redirectAttributes.addFlashAttribute("successMessage", "Department added successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    @PostMapping("/departments/{id}/update")
    public String updateDepartment(@PathVariable Long id,
                                   @Valid @ModelAttribute DepartmentDto dto,
                                   BindingResult bindingResult,
                                   RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid department details provided.");
            return "redirect:/admin/departments";
        }
        try {
            departmentService.update(id, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Department updated successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    @PostMapping("/departments/{id}/delete")
    public String deleteDepartment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            departmentService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Department deleted.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    // --- Doctors ---

    @GetMapping("/doctors")
    public String listDoctors(@RequestParam(required = false) String keyword,
                              @RequestParam(required = false) Long departmentId,
                              @RequestParam(defaultValue = "0") int page,
                              Model model) {
        Page<Doctor> doctorPage = doctorService.searchPaged(keyword, departmentId, page, PAGE_SIZE);
        model.addAttribute("doctorPage", doctorPage);
        model.addAttribute("doctors", doctorPage.getContent());
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedDepartmentId", departmentId);
        model.addAttribute("activePage", "doctors");
        return "admin/doctors";
    }

    @GetMapping("/doctors/new")
    public String newDoctorForm(Model model) {
        model.addAttribute("doctorForm", new DoctorFormDto());
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("isEdit", false);
        model.addAttribute("activePage", "doctors");
        return "admin/doctor-form";
    }

    @PostMapping("/doctors/new")
    public String createDoctor(@Valid @ModelAttribute("doctorForm") DoctorFormDto dto,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("departments", departmentService.findAll());
            model.addAttribute("isEdit", false);
            model.addAttribute("activePage", "doctors");
            return "admin/doctor-form";
        }
        try {
            doctorService.create(dto);
            redirectAttributes.addFlashAttribute("successMessage", "Doctor account created successfully.");
            return "redirect:/admin/doctors";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("departments", departmentService.findAll());
            model.addAttribute("isEdit", false);
            model.addAttribute("activePage", "doctors");
            return "admin/doctor-form";
        }
    }

    @GetMapping("/doctors/{id}/edit")
    public String editDoctorForm(@PathVariable Long id, Model model) {
        Doctor doctor = doctorService.findById(id);
        DoctorFormDto dto = new DoctorFormDto();
        dto.setId(doctor.getId());
        dto.setFullName(doctor.getUser().getFullName());
        dto.setEmail(doctor.getUser().getEmail());
        dto.setPhone(doctor.getUser().getPhone());
        dto.setDepartmentId(doctor.getDepartment().getId());
        dto.setSpecialization(doctor.getSpecialization());
        dto.setQualification(doctor.getQualification());
        dto.setExperienceYears(doctor.getExperienceYears());
        dto.setConsultationFee(doctor.getConsultationFee());
        dto.setAvailableDays(doctor.getAvailableDays());
        dto.setAvailableTimeSlot(doctor.getAvailableTimeSlot());
        dto.setEnabled(doctor.getUser().isEnabled());

        model.addAttribute("doctorForm", dto);
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("isEdit", true);
        model.addAttribute("activePage", "doctors");
        return "admin/doctor-form";
    }

    @PostMapping("/doctors/{id}/edit")
    public String updateDoctor(@PathVariable Long id,
                               @Valid @ModelAttribute("doctorForm") DoctorFormDto dto,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("departments", departmentService.findAll());
            model.addAttribute("isEdit", true);
            model.addAttribute("activePage", "doctors");
            return "admin/doctor-form";
        }
        try {
            doctorService.updateByAdmin(id, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Doctor details updated successfully.");
            return "redirect:/admin/doctors";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("departments", departmentService.findAll());
            model.addAttribute("isEdit", true);
            model.addAttribute("activePage", "doctors");
            return "admin/doctor-form";
        }
    }

    @PostMapping("/doctors/{id}/toggle")
    public String toggleDoctorStatus(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        doctorService.toggleStatus(id);
        redirectAttributes.addFlashAttribute("successMessage", "Doctor status updated.");
        return "redirect:/admin/doctors";
    }

    @PostMapping("/doctors/{id}/delete")
    public String deleteDoctor(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            doctorService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Doctor deleted successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/doctors";
    }

    // --- Patients (Full CRUD) ---

    @GetMapping("/patients")
    public String listPatients(@RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "0") int page,
                               Model model) {
        Page<Patient> patientPage = patientService.searchPaged(keyword, page, PAGE_SIZE);
        model.addAttribute("patientPage", patientPage);
        model.addAttribute("patients", patientPage.getContent());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("activePage", "patients");
        return "admin/patients";
    }

    @GetMapping("/patients/new")
    public String newPatientForm(Model model) {
        model.addAttribute("patientForm", new PatientAdminFormDto());
        model.addAttribute("genders", Gender.values());
        model.addAttribute("isEdit", false);
        model.addAttribute("activePage", "patients");
        return "admin/patient-form";
    }

    @PostMapping("/patients/new")
    public String createPatient(@Valid @ModelAttribute("patientForm") PatientAdminFormDto dto,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("genders", Gender.values());
            model.addAttribute("isEdit", false);
            model.addAttribute("activePage", "patients");
            return "admin/patient-form";
        }
        try {
            patientService.createByAdmin(dto);
            redirectAttributes.addFlashAttribute("successMessage", "Patient account created successfully.");
            return "redirect:/admin/patients";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("genders", Gender.values());
            model.addAttribute("isEdit", false);
            model.addAttribute("activePage", "patients");
            return "admin/patient-form";
        }
    }

    @GetMapping("/patients/{id}/edit")
    public String editPatientForm(@PathVariable Long id, Model model) {
        Patient patient = patientService.findById(id);
        PatientAdminFormDto dto = new PatientAdminFormDto();
        dto.setId(patient.getId());
        dto.setFullName(patient.getUser().getFullName());
        dto.setEmail(patient.getUser().getEmail());
        dto.setPhone(patient.getUser().getPhone());
        dto.setDateOfBirth(patient.getDateOfBirth());
        dto.setGender(patient.getGender());
        dto.setBloodGroup(patient.getBloodGroup());
        dto.setAddress(patient.getAddress());
        dto.setEmergencyContact(patient.getEmergencyContact());
        dto.setEnabled(patient.getUser().isEnabled());

        model.addAttribute("patientForm", dto);
        model.addAttribute("genders", Gender.values());
        model.addAttribute("isEdit", true);
        model.addAttribute("activePage", "patients");
        return "admin/patient-form";
    }

    @PostMapping("/patients/{id}/edit")
    public String updatePatient(@PathVariable Long id,
                                @Valid @ModelAttribute("patientForm") PatientAdminFormDto dto,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("genders", Gender.values());
            model.addAttribute("isEdit", true);
            model.addAttribute("activePage", "patients");
            return "admin/patient-form";
        }
        try {
            patientService.updateByAdmin(id, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Patient record updated successfully.");
            return "redirect:/admin/patients";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("genders", Gender.values());
            model.addAttribute("isEdit", true);
            model.addAttribute("activePage", "patients");
            return "admin/patient-form";
        }
    }

    @PostMapping("/patients/{id}/delete")
    public String deletePatient(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            patientService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Patient deleted successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/patients";
    }

    // --- Appointments ---

    @GetMapping("/appointments")
    public String listAppointments(@RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) AppointmentStatus status,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                   @RequestParam(defaultValue = "0") int page,
                                   Model model) {
        Page<Appointment> appointmentPage = appointmentService.searchPaged(keyword, status, date, page, PAGE_SIZE);
        model.addAttribute("appointmentPage", appointmentPage);
        model.addAttribute("appointments", appointmentPage.getContent());
        model.addAttribute("statuses", AppointmentStatus.values());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedDate", date);
        model.addAttribute("activePage", "appointments");
        return "admin/appointments";
    }

    @PostMapping("/appointments/{id}/status")
    public String updateAppointmentStatus(@PathVariable Long id,
                                          @RequestParam AppointmentStatus status,
                                          RedirectAttributes redirectAttributes) {
        try {
            appointmentService.updateStatusByAdmin(id, status);
            redirectAttributes.addFlashAttribute("successMessage", "Appointment status updated to " + status + ".");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/appointments";
    }

    @PostMapping("/appointments/{id}/delete")
    public String deleteAppointment(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            appointmentService.deleteByAdmin(id);
            redirectAttributes.addFlashAttribute("successMessage", "Appointment deleted.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/appointments";
    }

    // --- Billing ---

    @GetMapping("/bills")
    public String listBills(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) PaymentStatus status,
                            @RequestParam(defaultValue = "0") int page,
                            Model model) {
        Page<Bill> billPage = billService.searchPaged(keyword, status, page, PAGE_SIZE);
        model.addAttribute("billPage", billPage);
        model.addAttribute("bills", billPage.getContent());
        model.addAttribute("paymentStatuses", PaymentStatus.values());
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedStatus", status);
        model.addAttribute("activePage", "bills");
        return "admin/bills";
    }

    @GetMapping("/bills/{id}")
    public String viewBillDetails(@PathVariable Long id, Model model) {
        Bill bill = billService.findById(id);
        model.addAttribute("bill", bill);
        if (!model.containsAttribute("itemForm")) {
            model.addAttribute("itemForm", new BillItemDto());
        }
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("activePage", "bills");
        return "admin/bill-details";
    }

    @PostMapping("/bills/{id}/items")
    public String addBillItem(@PathVariable Long id,
                              @Valid @ModelAttribute("itemForm") BillItemDto dto,
                              BindingResult bindingResult,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please enter a valid item description, quantity, and price.");
            return "redirect:/admin/bills/" + id;
        }
        try {
            billService.addItem(id, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Billing item added and total recalculated.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/bills/" + id;
    }

    @PostMapping("/bills/{billId}/items/{itemId}/delete")
    public String removeBillItem(@PathVariable Long billId,
                                 @PathVariable Long itemId,
                                 RedirectAttributes redirectAttributes) {
        try {
            billService.removeItem(billId, itemId);
            redirectAttributes.addFlashAttribute("successMessage", "Billing item removed.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/bills/" + billId;
    }

    @PostMapping("/bills/{id}/charges")
    public String updateBillCharges(@PathVariable Long id,
                                    @Valid @ModelAttribute BillUpdateDto dto,
                                    BindingResult bindingResult,
                                    RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Charges must be valid non-negative amounts.");
            return "redirect:/admin/bills";
        }
        try {
            billService.updateCharges(id, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Bill charges updated.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/bills";
    }

    @PostMapping("/bills/{id}/pay")
    public String markBillAsPaid(@PathVariable Long id,
                                 @RequestParam(defaultValue = "CASH") PaymentMethod method,
                                 RedirectAttributes redirectAttributes) {
        try {
            String txnRef = "TXN-" + id + "-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            billService.markAsPaid(id, method, txnRef);
            redirectAttributes.addFlashAttribute("successMessage", "Demo payment recorded! Bill marked as PAID.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/bills";
    }

    @PostMapping("/bills/{id}/cancel")
    public String cancelBill(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            billService.cancelBill(id);
            redirectAttributes.addFlashAttribute("successMessage", "Bill marked as CANCELLED.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/bills";
    }

    @GetMapping("/bills/{id}/invoice")
    public String viewInvoice(@PathVariable Long id, Model model) {
        Bill bill = billService.findById(id);
        model.addAttribute("bill", bill);
        model.addAttribute("backUrl", "/admin/bills");
        return "shared/invoice";
    }
}
