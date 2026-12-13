package com.hms.service;

import com.hms.dto.AppointmentDto;
import com.hms.dto.MedicalRecordDto;
import com.hms.entity.*;
import com.hms.enums.AppointmentStatus;
import com.hms.enums.Role;
import com.hms.exception.BusinessValidationException;
import com.hms.repository.AppointmentRepository;
import com.hms.repository.BillRepository;
import com.hms.repository.MedicalRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private PatientService patientService;
    @Mock
    private DoctorService doctorService;
    @Mock
    private MedicalRecordRepository medicalRecordRepository;
    @Mock
    private BillRepository billRepository;

    @InjectMocks
    private AppointmentService appointmentService;

    private Patient patient;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        User patientUser = new User("John Carter", "patient@hms.com", "hashed", "555-0200", Role.ROLE_PATIENT);
        patient = new Patient();
        patient.setId(1L);
        patient.setUser(patientUser);

        User doctorUser = new User("Dr. Aarav Sharma", "dr.sharma@hms.com", "hashed", "555-0101", Role.ROLE_DOCTOR);
        doctor = new Doctor();
        doctor.setId(2L);
        doctor.setUser(doctorUser);
        doctor.setConsultationFee(new BigDecimal("80.00"));
    }

    @Test
    void bookAppointment_throwsWhenSlotAlreadyBooked() {
        AppointmentDto dto = new AppointmentDto();
        dto.setDoctorId(2L);
        dto.setAppointmentDate(LocalDate.now().plusDays(1));
        dto.setAppointmentTime(LocalTime.of(10, 0));
        dto.setReason("Routine checkup");

        when(patientService.findByEmail("patient@hms.com")).thenReturn(patient);
        when(doctorService.findById(2L)).thenReturn(doctor);
        when(appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                2L, dto.getAppointmentDate(), dto.getAppointmentTime(), AppointmentStatus.CANCELLED))
                .thenReturn(true);

        assertThrows(BusinessValidationException.class,
                () -> appointmentService.bookAppointment("patient@hms.com", dto));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void cancelByPatient_throwsWhenAnotherPatientAttemptsCancel() {
        Appointment appt = new Appointment();
        appt.setId(10L);
        appt.setPatient(patient);
        appt.setStatus(AppointmentStatus.PENDING);

        when(appointmentRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(appt));

        assertThrows(AccessDeniedException.class,
                () -> appointmentService.cancelByPatient(10L, "other@hms.com"));
    }

    @Test
    void completeWithMedicalRecord_savesRecordAndCreatesBill() {
        Appointment appt = new Appointment();
        appt.setId(10L);
        appt.setPatient(patient);
        appt.setDoctor(doctor);
        appt.setStatus(AppointmentStatus.CONFIRMED);

        MedicalRecordDto dto = new MedicalRecordDto();
        dto.setDiagnosis("Seasonal flu");
        dto.setPrescription("Rest and fluids");
        dto.setDoctorNotes("Follow up in 5 days");

        when(appointmentRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(appt));
        when(medicalRecordRepository.findByAppointmentId(10L)).thenReturn(Optional.empty());
        when(billRepository.findByAppointmentId(10L)).thenReturn(Optional.empty());

        appointmentService.completeWithMedicalRecord(10L, "dr.sharma@hms.com", dto);

        assertEquals(AppointmentStatus.COMPLETED, appt.getStatus());
        verify(medicalRecordRepository, times(1)).save(any(MedicalRecord.class));
        verify(billRepository, times(1)).save(any(Bill.class));
    }

    @Test
    void findByPatientEmailAndStatus_filtersWhenStatusProvided() {
        Appointment appt = new Appointment();
        appt.setId(5L);
        appt.setStatus(AppointmentStatus.PENDING);

        when(patientService.findByEmail("patient@hms.com")).thenReturn(patient);
        when(appointmentRepository.findByPatientIdAndStatusWithDetails(1L, AppointmentStatus.PENDING))
                .thenReturn(List.of(appt));

        List<Appointment> result = appointmentService.findByPatientEmailAndStatus("patient@hms.com", AppointmentStatus.PENDING);

        assertEquals(1, result.size());
        verify(appointmentRepository, times(1))
                .findByPatientIdAndStatusWithDetails(1L, AppointmentStatus.PENDING);
        verify(appointmentRepository, never()).findByPatientIdWithDetails(anyLong());
    }

    @Test
    void findByPatientEmailAndStatus_returnsAllWhenStatusIsNull() {
        when(patientService.findByEmail("patient@hms.com")).thenReturn(patient);
        when(appointmentRepository.findByPatientIdWithDetails(1L)).thenReturn(List.of());

        appointmentService.findByPatientEmailAndStatus("patient@hms.com", null);

        verify(appointmentRepository, times(1)).findByPatientIdWithDetails(1L);
        verify(appointmentRepository, never()).findByPatientIdAndStatusWithDetails(anyLong(), any());
    }
}
