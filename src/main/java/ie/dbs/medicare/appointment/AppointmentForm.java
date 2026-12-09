package ie.dbs.medicare.appointment;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

public class AppointmentForm {
    @NotNull(message = "Select a doctor")
    @Positive
    private Long doctorId;

    @NotNull(message = "Select a patient")
    @Positive
    private Long patientId;

    @NotNull(message = "Choose an appointment date and time")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime appointmentTime;

    @NotNull(message = "Select a status")
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @NotBlank(message = "Enter a short reason for the appointment")
    @Size(max = 500, message = "Use no more than 500 characters")
    private String reason;

    public AppointmentForm() {
    }

    public AppointmentForm(Appointment appointment) {
        doctorId = appointment.getDoctor().getId();
        patientId = appointment.getPatient().getId();
        appointmentTime = appointment.getAppointmentTime();
        status = appointment.getStatus();
        reason = appointment.getReason();
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public LocalDateTime getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(LocalDateTime appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.strip();
    }
}
