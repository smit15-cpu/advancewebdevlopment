package ie.dbs.medicare.patient;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

public class PatientForm {
    @NotBlank(message = "Enter the patient's name")
    @Size(min = 2, max = 100, message = "Use between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Enter an email address")
    @Email(message = "Enter a valid email address")
    @Size(max = 160)
    private String email;

    @NotBlank(message = "Enter a phone number")
    @Pattern(regexp = "(?=[+0-9() .-]*[0-9])[+0-9() .-]{7,25}", message = "Use a phone number of 7 to 25 characters")
    private String phone;

    @NotNull(message = "Enter a date of birth")
    @PastOrPresent(message = "Date of birth cannot be in the future")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    public PatientForm() {
    }

    public PatientForm(Patient patient) {
        name = patient.getName();
        email = patient.getEmail();
        phone = patient.getPhone();
        dateOfBirth = patient.getDateOfBirth();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.strip();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.strip();
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }
}
