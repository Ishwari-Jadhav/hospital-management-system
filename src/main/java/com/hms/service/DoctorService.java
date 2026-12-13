package com.hms.service;

import com.hms.dto.DoctorFormDto;
import com.hms.dto.DoctorProfileDto;
import com.hms.entity.Department;
import com.hms.entity.Doctor;
import com.hms.entity.Patient;
import com.hms.entity.User;
import com.hms.enums.Role;
import com.hms.exception.BusinessValidationException;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.AppointmentRepository;
import com.hms.repository.DoctorRepository;
import com.hms.repository.PatientRepository;
import com.hms.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final DepartmentService departmentService;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(DoctorRepository doctorRepository,
                         UserRepository userRepository,
                         PatientRepository patientRepository,
                         AppointmentRepository appointmentRepository,
                         DepartmentService departmentService,
                         PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.departmentService = departmentService;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Doctor> findAll() {
        return doctorRepository.findAllWithDetails();
    }

    public Page<Doctor> searchPaged(String keyword, Long departmentId, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return doctorRepository.searchDoctors(cleanKeyword, departmentId, PageRequest.of(Math.max(0, page), size));
    }

    public long countAll() {
        return doctorRepository.count();
    }

    public List<Doctor> findAllActive() {
        return doctorRepository.findAllActiveWithDetails();
    }

    public List<Doctor> findActiveByDepartment(Long departmentId) {
        return doctorRepository.findActiveByDepartmentId(departmentId);
    }

    public Doctor findById(Long id) {
        return doctorRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with ID: " + id));
    }

    public Doctor findByEmail(String email) {
        return doctorRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found for: " + email));
    }

    public Patient getAssignedPatientForDoctor(String doctorEmail, Long patientId) {
        Doctor doctor = findByEmail(doctorEmail);
        if (!appointmentRepository.existsByDoctorIdAndPatientId(doctor.getId(), patientId)) {
            throw new AccessDeniedException("You are not authorized to view details for an unassigned patient.");
        }
        return patientRepository.findByIdWithUser(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with ID: " + patientId));
    }

    @Transactional
    public Doctor create(DoctorFormDto dto) {
        String normalizedEmail = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessValidationException("Email is already registered: " + normalizedEmail);
        }
        if (dto.getPassword() == null || dto.getPassword().trim().length() < 6) {
            throw new BusinessValidationException("Password must be at least 6 characters when creating a doctor.");
        }

        Department department = departmentService.findById(dto.getDepartmentId());

        User user = new User(
                dto.getFullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(dto.getPassword()),
                dto.getPhone().trim(),
                Role.ROLE_DOCTOR
        );
        user.setEnabled(dto.isEnabled());

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setDepartment(department);
        doctor.setSpecialization(dto.getSpecialization().trim());
        doctor.setQualification(dto.getQualification().trim());
        doctor.setExperienceYears(dto.getExperienceYears());
        doctor.setConsultationFee(dto.getConsultationFee());
        doctor.setAvailableDays(dto.getAvailableDays().trim());
        doctor.setAvailableTimeSlot(dto.getAvailableTimeSlot().trim());

        return doctorRepository.save(doctor);
    }

    @Transactional
    public Doctor updateByAdmin(Long id, DoctorFormDto dto) {
        Doctor doctor = findById(id);
        User user = doctor.getUser();
        String normalizedEmail = dto.getEmail().trim().toLowerCase();

        userRepository.findByEmail(normalizedEmail).ifPresent(other -> {
            if (!other.getId().equals(user.getId())) {
                throw new BusinessValidationException("Another user already uses email: " + normalizedEmail);
            }
        });

        Department department = departmentService.findById(dto.getDepartmentId());

        user.setFullName(dto.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(dto.getPhone().trim());
        user.setEnabled(dto.isEnabled());
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            if (dto.getPassword().trim().length() < 6) {
                throw new BusinessValidationException("New password must be at least 6 characters.");
            }
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
        }

        doctor.setDepartment(department);
        doctor.setSpecialization(dto.getSpecialization().trim());
        doctor.setQualification(dto.getQualification().trim());
        doctor.setExperienceYears(dto.getExperienceYears());
        doctor.setConsultationFee(dto.getConsultationFee());
        doctor.setAvailableDays(dto.getAvailableDays().trim());
        doctor.setAvailableTimeSlot(dto.getAvailableTimeSlot().trim());

        return doctorRepository.save(doctor);
    }

    @Transactional
    public void updateOwnProfile(String email, DoctorProfileDto dto) {
        Doctor doctor = findByEmail(email);
        doctor.getUser().setFullName(dto.getFullName().trim());
        doctor.getUser().setPhone(dto.getPhone().trim());
        doctor.setAvailableDays(dto.getAvailableDays().trim());
        doctor.setAvailableTimeSlot(dto.getAvailableTimeSlot().trim());
        doctorRepository.save(doctor);
    }

    @Transactional
    public void toggleStatus(Long id) {
        Doctor doctor = findById(id);
        doctor.getUser().setEnabled(!doctor.getUser().isEnabled());
        doctorRepository.save(doctor);
    }

    @Transactional
    public void delete(Long id) {
        Doctor doctor = findById(id);
        if (appointmentRepository.existsByDoctorId(id)) {
            throw new BusinessValidationException(
                    "Cannot delete doctor with existing appointments; disable their account instead.");
        }
        doctorRepository.delete(doctor);
    }
}
