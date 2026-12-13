package com.hms.service;

import com.hms.entity.Doctor;
import com.hms.entity.MedicalRecord;
import com.hms.entity.Patient;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.MedicalRecordRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final PatientService patientService;
    private final DoctorService doctorService;

    public MedicalRecordService(MedicalRecordRepository medicalRecordRepository,
                                PatientService patientService,
                                DoctorService doctorService) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.patientService = patientService;
        this.doctorService = doctorService;
    }

    public List<MedicalRecord> findByPatientEmail(String email) {
        Patient patient = patientService.findByEmail(email);
        return medicalRecordRepository.findByPatientIdWithDetails(patient.getId());
    }

    public List<MedicalRecord> findByDoctorEmail(String doctorEmail) {
        Doctor doctor = doctorService.findByEmail(doctorEmail);
        return medicalRecordRepository.findByDoctorIdWithDetails(doctor.getId());
    }

    public List<MedicalRecord> findByDoctorEmailAndPatientId(String doctorEmail, Long patientId) {
        Doctor doctor = doctorService.findByEmail(doctorEmail);
        return medicalRecordRepository.findByDoctorIdAndPatientIdWithDetails(doctor.getId(), patientId);
    }

    public MedicalRecord findByIdForPatient(Long recordId, String patientEmail) {
        MedicalRecord record = medicalRecordRepository.findByIdWithDetails(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found with ID: " + recordId));
        if (!record.getAppointment().getPatient().getUser().getEmail().equals(patientEmail)) {
            throw new AccessDeniedException("You are not authorized to view this medical record.");
        }
        return record;
    }

    public MedicalRecord findByIdForDoctor(Long recordId, String doctorEmail) {
        MedicalRecord record = medicalRecordRepository.findByIdWithDetails(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found with ID: " + recordId));
        if (!record.getAppointment().getDoctor().getUser().getEmail().equals(doctorEmail)) {
            throw new AccessDeniedException("You are not authorized to view another doctor's consultation record.");
        }
        return record;
    }
}
