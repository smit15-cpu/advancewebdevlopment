package ie.dbs.medicare.waitlist;

import ie.dbs.medicare.doctor.Doctor;
import ie.dbs.medicare.patient.Patient;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "waitlist_entries")
public class WaitlistEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, unique = true)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_doctor_id")
    private Doctor preferredDoctor;

    @Column(name = "available_from", nullable = false)
    private LocalDateTime availableFrom;

    @Column(name = "available_until", nullable = false)
    private LocalDateTime availableUntil;

    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    @Column(nullable = false, length = 500)
    private String reason;

    protected WaitlistEntry() {
    }

    WaitlistEntry(Patient patient, Doctor preferredDoctor, WaitlistForm form, LocalDateTime joinedAt) {
        this.patient = patient;
        this.preferredDoctor = preferredDoctor;
        this.availableFrom = form.getAvailableFrom();
        this.availableUntil = form.getAvailableUntil();
        this.joinedAt = joinedAt;
        this.reason = form.getReason();
    }

    public Long getId() {
        return id;
    }

    public Patient getPatient() {
        return patient;
    }

    public Doctor getPreferredDoctor() {
        return preferredDoctor;
    }

    public LocalDateTime getAvailableFrom() {
        return availableFrom;
    }

    public LocalDateTime getAvailableUntil() {
        return availableUntil;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public String getReason() {
        return reason;
    }
}
