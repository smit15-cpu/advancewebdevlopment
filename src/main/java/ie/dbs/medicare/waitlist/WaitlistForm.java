package ie.dbs.medicare.waitlist;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public class WaitlistForm {
    @NotNull(message = "Select a patient")
    @Positive
    private Long patientId;

    @Positive
    private Long preferredDoctorId;

    @NotNull(message = "Enter the earliest date and time")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime availableFrom;

    @NotNull(message = "Enter the latest date and time")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime availableUntil;

    @NotBlank(message = "Enter a short reason for the visit")
    @Size(max = 500, message = "Use no more than 500 characters")
    private String reason;

    public Long getPatientId() {
        return patientId;
    }

    public void setPatientId(Long patientId) {
        this.patientId = patientId;
    }

    public Long getPreferredDoctorId() {
        return preferredDoctorId;
    }

    public void setPreferredDoctorId(Long preferredDoctorId) {
        this.preferredDoctorId = preferredDoctorId;
    }

    public LocalDateTime getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(LocalDateTime availableFrom) {
        this.availableFrom = availableFrom;
    }

    public LocalDateTime getAvailableUntil() {
        return availableUntil;
    }

    public void setAvailableUntil(LocalDateTime availableUntil) {
        this.availableUntil = availableUntil;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.strip();
    }
}
