package com.hms.controller;

import com.hms.entity.Doctor;
import com.hms.service.AppointmentService;
import com.hms.service.DoctorService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ApiLookupController {

    private final DoctorService doctorService;
    private final AppointmentService appointmentService;

    public ApiLookupController(DoctorService doctorService, AppointmentService appointmentService) {
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/doctors")
    public List<DoctorOption> getDoctorsByDepartment(@RequestParam(required = false) Long departmentId) {
        List<Doctor> doctors = (departmentId != null)
                ? doctorService.findActiveByDepartment(departmentId)
                : doctorService.findAllActive();

        return doctors.stream()
                .map(d -> new DoctorOption(
                        d.getId(),
                        d.getUser().getFullName(),
                        d.getSpecialization(),
                        d.getConsultationFee(),
                        d.getAvailableDays(),
                        d.getAvailableTimeSlot()
                ))
                .toList();
    }

    @GetMapping("/doctors/{doctorId}/booked-slots")
    public List<String> getBookedSlots(@PathVariable Long doctorId,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getBookedTimesForDoctorOnDate(doctorId, date);
    }

    public record DoctorOption(
            Long id,
            String fullName,
            String specialization,
            BigDecimal consultationFee,
            String availableDays,
            String availableTimeSlot
    ) {}
}
