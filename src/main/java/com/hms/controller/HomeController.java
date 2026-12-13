package com.hms.controller;

import com.hms.service.DepartmentService;
import com.hms.service.DoctorService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class HomeController {

    private final DepartmentService departmentService;
    private final DoctorService doctorService;

    public HomeController(DepartmentService departmentService, DoctorService doctorService) {
        this.departmentService = departmentService;
        this.doctorService = doctorService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("doctors", doctorService.findAllActive());
        model.addAttribute("activeNav", "home");
        return "index";
    }

    @GetMapping("/about")
    public String about(Model model) {
        model.addAttribute("activeNav", "about");
        return "about";
    }

    @GetMapping("/departments")
    public String publicDepartments(Model model) {
        var departments = departmentService.findAll();
        var activeDoctors = doctorService.findAllActive();
        java.util.Map<Long, Long> doctorCounts = activeDoctors.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        d -> d.getDepartment().getId(),
                        java.util.stream.Collectors.counting()
                ));
        model.addAttribute("departments", departments);
        model.addAttribute("doctorCounts", doctorCounts);
        model.addAttribute("activeNav", "departments");
        return "departments";
    }

    @GetMapping("/doctors")
    public String publicDoctors(@RequestParam(required = false) Long departmentId, Model model) {
        model.addAttribute("departments", departmentService.findAll());
        model.addAttribute("selectedDepartmentId", departmentId);
        if (departmentId != null) {
            model.addAttribute("doctors", doctorService.findActiveByDepartment(departmentId));
        } else {
            model.addAttribute("doctors", doctorService.findAllActive());
        }
        model.addAttribute("activeNav", "doctors");
        return "doctors";
    }

    @GetMapping("/dashboard")
    public String redirectToRoleDashboard(Authentication authentication) {
        if (authentication == null) {
            return "redirect:/login";
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (isAdmin) {
            return "redirect:/admin/dashboard";
        }
        boolean isDoctor = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_DOCTOR"));
        if (isDoctor) {
            return "redirect:/doctor/dashboard";
        }
        return "redirect:/patient/dashboard";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "error/403";
    }

    @GetMapping("/test")
    @ResponseBody
    public String healthCheck() {
        return "CarePulse HMS Spring Boot backend is running!";
    }
}
