package com.hms.service;

import com.hms.dto.PatientRegistrationDto;
import com.hms.entity.Patient;
import com.hms.entity.User;
import com.hms.enums.Role;
import com.hms.exception.BusinessValidationException;
import com.hms.repository.PatientRepository;
import com.hms.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository,
                       PatientRepository patientRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Patient registerPatient(PatientRegistrationDto dto) {
        String normalizedEmail = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessValidationException("An account with this email already exists.");
        }

        User user = new User(
                dto.getFullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(dto.getPassword()),
                dto.getPhone().trim(),
                Role.ROLE_PATIENT
        );

        Patient patient = new Patient();
        patient.setUser(user);
        patient.setDateOfBirth(dto.getDateOfBirth());
        patient.setGender(dto.getGender());
        patient.setBloodGroup(dto.getBloodGroup());
        patient.setAddress(dto.getAddress());
        patient.setEmergencyContact(dto.getEmergencyContact());

        return patientRepository.save(patient);
    }
}
