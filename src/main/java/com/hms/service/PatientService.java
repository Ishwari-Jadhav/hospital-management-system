package com.hms.service;

import com.hms.dto.PatientAdminFormDto;
import com.hms.dto.PatientProfileDto;
import com.hms.entity.Patient;
import com.hms.entity.User;
import com.hms.enums.Role;
import com.hms.exception.BusinessValidationException;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.AppointmentRepository;
import com.hms.repository.PatientRepository;
import com.hms.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;

    public PatientService(PatientRepository patientRepository,
                          UserRepository userRepository,
                          AppointmentRepository appointmentRepository,
                          PasswordEncoder passwordEncoder) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Patient> findAll() {
        return patientRepository.findAllWithUser();
    }

    public Page<Patient> searchPaged(String keyword, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return patientRepository.searchPatients(cleanKeyword, PageRequest.of(Math.max(0, page), size));
    }

    public long countAll() {
        return patientRepository.count();
    }

    public Patient findById(Long id) {
        return patientRepository.findByIdWithUser(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with ID: " + id));
    }

    public Patient findByEmail(String email) {
        return patientRepository.findByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found for: " + email));
    }

    @Transactional
    public Patient createByAdmin(PatientAdminFormDto dto) {
        String normalizedEmail = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessValidationException("Email is already registered: " + normalizedEmail);
        }
        if (dto.getPassword() == null || dto.getPassword().trim().length() < 6) {
            throw new BusinessValidationException("Password must be at least 6 characters when creating a patient.");
        }

        User user = new User(
                dto.getFullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(dto.getPassword()),
                dto.getPhone().trim(),
                Role.ROLE_PATIENT
        );
        user.setEnabled(dto.isEnabled());

        Patient patient = new Patient();
        patient.setUser(user);
        patient.setDateOfBirth(dto.getDateOfBirth());
        patient.setGender(dto.getGender());
        patient.setBloodGroup(dto.getBloodGroup());
        patient.setAddress(dto.getAddress());
        patient.setEmergencyContact(dto.getEmergencyContact());
        return patientRepository.save(patient);
    }

    @Transactional
    public Patient updateByAdmin(Long id, PatientAdminFormDto dto) {
        Patient patient = findById(id);
        User user = patient.getUser();
        String normalizedEmail = dto.getEmail().trim().toLowerCase();

        userRepository.findByEmail(normalizedEmail).ifPresent(other -> {
            if (!other.getId().equals(user.getId())) {
                throw new BusinessValidationException("Another user already uses email: " + normalizedEmail);
            }
        });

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

        patient.setDateOfBirth(dto.getDateOfBirth());
        patient.setGender(dto.getGender());
        patient.setBloodGroup(dto.getBloodGroup());
        patient.setAddress(dto.getAddress());
        patient.setEmergencyContact(dto.getEmergencyContact());
        return patientRepository.save(patient);
    }

    @Transactional
    public void delete(Long id) {
        Patient patient = findById(id);
        if (appointmentRepository.existsByPatientId(id)) {
            throw new BusinessValidationException("Cannot delete patient who has existing appointments.");
        }
        patientRepository.delete(patient);
    }

    @Transactional
    public void updateOwnProfile(String email, PatientProfileDto dto) {
        Patient patient = findByEmail(email);
        patient.getUser().setFullName(dto.getFullName().trim());
        patient.getUser().setPhone(dto.getPhone().trim());
        patient.setDateOfBirth(dto.getDateOfBirth());
        patient.setGender(dto.getGender());
        patient.setBloodGroup(dto.getBloodGroup());
        patient.setAddress(dto.getAddress());
        patient.setEmergencyContact(dto.getEmergencyContact());
        patientRepository.save(patient);
    }
}
