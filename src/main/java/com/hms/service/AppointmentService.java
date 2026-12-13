package com.hms.service;

import com.hms.dto.AppointmentDto;
import com.hms.dto.MedicalRecordDto;
import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.PaymentStatus;
import com.hms.exception.BusinessValidationException;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.AppointmentRepository;
import com.hms.repository.BillRepository;
import com.hms.repository.MedicalRecordRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PatientService patientService;
    private final DoctorService doctorService;
    private final MedicalRecordRepository medicalRecordRepository;
    private final BillRepository billRepository;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              PatientService patientService,
                              DoctorService doctorService,
                              MedicalRecordRepository medicalRecordRepository,
                              BillRepository billRepository) {
        this.appointmentRepository = appointmentRepository;
        this.patientService = patientService;
        this.doctorService = doctorService;
        this.medicalRecordRepository = medicalRecordRepository;
        this.billRepository = billRepository;
    }

    public List<Appointment> findAll() {
        return appointmentRepository.findAllWithDetails();
    }

    public Page<Appointment> searchPaged(String keyword, AppointmentStatus status, LocalDate date, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return appointmentRepository.searchAppointments(cleanKeyword, status, date, PageRequest.of(Math.max(0, page), size));
    }

    @Transactional
    public void deleteByAdmin(Long id) {
        Appointment appointment = findById(id);
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new BusinessValidationException("Completed appointments with clinical records cannot be deleted.");
        }
        appointmentRepository.delete(appointment);
    }

    public List<Appointment> findByPatientEmail(String email) {
        Patient patient = patientService.findByEmail(email);
        return appointmentRepository.findByPatientIdWithDetails(patient.getId());
    }

    public List<Appointment> findByPatientEmailAndStatus(String email, AppointmentStatus status) {
        Patient patient = patientService.findByEmail(email);
        if (status == null) {
            return appointmentRepository.findByPatientIdWithDetails(patient.getId());
        }
        return appointmentRepository.findByPatientIdAndStatusWithDetails(patient.getId(), status);
    }



    public List<Appointment> findByDoctorEmail(String email) {
        Doctor doctor = doctorService.findByEmail(email);
        return appointmentRepository.findByDoctorIdWithDetails(doctor.getId());
    }

    public List<Appointment> findTodaysAppointmentsForDoctor(String email) {
        Doctor doctor = doctorService.findByEmail(email);
        return appointmentRepository.findByDoctorIdAndDateWithDetails(doctor.getId(), LocalDate.now());
    }

    public Page<Appointment> searchDoctorAppointmentsPaged(String email, String keyword, AppointmentStatus status,
                                                         LocalDate date, int page, int size) {
        Doctor doctor = doctorService.findByEmail(email);
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return appointmentRepository.searchDoctorAppointments(
                doctor.getId(), cleanKeyword, status, date, PageRequest.of(Math.max(0, page), size));
    }

    public Appointment findById(Long id) {
        return appointmentRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with ID: " + id));
    }

    public Appointment findByIdForDoctor(Long id, String doctorEmail) {
        Appointment appointment = findById(id);
        if (!appointment.getDoctor().getUser().getEmail().equals(doctorEmail)) {
            throw new AccessDeniedException("You are not authorized to access this appointment.");
        }
        return appointment;
    }

    @Transactional
    public Appointment bookAppointment(String patientEmail, AppointmentDto dto) {
        Patient patient = patientService.findByEmail(patientEmail);
        Doctor doctor = doctorService.findById(dto.getDoctorId());

        if (!doctor.getUser().isEnabled()) {
            throw new BusinessValidationException("The selected doctor is currently unavailable.");
        }
        if (dto.getDepartmentId() != null && !doctor.getDepartment().getId().equals(dto.getDepartmentId())) {
            throw new BusinessValidationException("Selected doctor does not belong to the chosen department.");
        }
        if (dto.getAppointmentDate().isBefore(LocalDate.now())) {
            throw new BusinessValidationException("Appointment date cannot be in the past.");
        }
        if (dto.getAppointmentDate().isEqual(LocalDate.now()) && dto.getAppointmentTime().isBefore(LocalTime.now())) {
            throw new BusinessValidationException("Selected appointment time has already passed today.");
        }

        boolean slotTaken = appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                doctor.getId(),
                dto.getAppointmentDate(),
                dto.getAppointmentTime(),
                AppointmentStatus.CANCELLED
        );
        if (slotTaken) {
            throw new BusinessValidationException("This doctor already has an appointment at the chosen date and time. Please select another slot.");
        }

        boolean patientBusy = appointmentRepository.existsByPatientIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                patient.getId(),
                dto.getAppointmentDate(),
                dto.getAppointmentTime(),
                AppointmentStatus.CANCELLED
        );
        if (patientBusy) {
            throw new BusinessValidationException("You already have another appointment booked at this exact date and time.");
        }

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(dto.getAppointmentDate());
        appointment.setAppointmentTime(dto.getAppointmentTime());
        appointment.setReason(dto.getReason().trim());
        appointment.setStatus(AppointmentStatus.PENDING);

        return appointmentRepository.save(appointment);
    }

    @Transactional
    public void cancelByPatient(Long appointmentId, String patientEmail) {
        Appointment appointment = findById(appointmentId);
        if (!appointment.getPatient().getUser().getEmail().equals(patientEmail)) {
            throw new AccessDeniedException("You can only cancel your own appointments.");
        }
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new BusinessValidationException("Completed appointments cannot be cancelled.");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BusinessValidationException("Appointment is already cancelled.");
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.save(appointment);
    }

    @Transactional
    public void updateStatusByAdmin(Long appointmentId, AppointmentStatus newStatus) {
        Appointment appointment = findById(appointmentId);
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new BusinessValidationException("Completed appointments cannot be changed.");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BusinessValidationException("Cancelled appointments cannot be reopened.");
        }
        appointment.setStatus(newStatus);
        appointmentRepository.save(appointment);
    }

    public List<String> getBookedTimesForDoctorOnDate(Long doctorId, LocalDate date) {
        return appointmentRepository.findBookedTimesForDoctorOnDate(doctorId, date).stream()
                .map(t -> String.format("%02d:%02d", t.getHour(), t.getMinute()))
                .toList();
    }

    @Transactional
    public void confirmByDoctor(Long appointmentId, String doctorEmail) {
        Appointment appointment = findByIdForDoctor(appointmentId, doctorEmail);
        if (appointment.getStatus() != AppointmentStatus.PENDING) {
            throw new BusinessValidationException("Only pending appointments can be confirmed.");
        }
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointmentRepository.save(appointment);
    }

    @Transactional
    public void cancelByDoctor(Long appointmentId, String doctorEmail) {
        Appointment appointment = findByIdForDoctor(appointmentId, doctorEmail);
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new BusinessValidationException("Completed appointments cannot be cancelled.");
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.save(appointment);
    }

    @Transactional
    public void completeWithMedicalRecord(Long appointmentId, String doctorEmail, MedicalRecordDto dto) {
        Appointment appointment = findByIdForDoctor(appointmentId, doctorEmail);
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BusinessValidationException("Cannot record diagnosis for a cancelled appointment.");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(appointment);

        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId)
                .orElseGet(MedicalRecord::new);
        record.setAppointment(appointment);
        record.setDiagnosis(dto.getDiagnosis().trim());
        record.setPrescription(dto.getPrescription().trim());
        record.setDoctorNotes(dto.getDoctorNotes() != null ? dto.getDoctorNotes().trim() : "");
        medicalRecordRepository.save(record);

        // Automatically generate a PENDING bill once the consultation is completed
        if (billRepository.findByAppointmentId(appointmentId).isEmpty()) {
            Bill bill = new Bill();
            bill.setAppointment(appointment);
            bill.setConsultationFee(appointment.getDoctor().getConsultationFee());
            bill.setMedicineCharges(BigDecimal.ZERO);
            bill.setOtherCharges(BigDecimal.ZERO);
            bill.recalculateTotal();
            bill.setPaymentStatus(PaymentStatus.PENDING);
            billRepository.save(bill);
        }
    }
}
