package ie.dbs.medicare.doctor;

import jakarta.validation.constraints.*;

public class DoctorForm {
    @NotBlank(message = "Enter the doctor's name")
    @Size(min = 2, max = 100, message = "Use between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Enter a specialisation")
    @Size(max = 80)
    private String specialisation;

    @NotBlank(message = "Enter an email address")
    @Email(message = "Enter a valid email address")
    @Size(max = 160)
    private String email;

    @NotBlank(message = "Enter a phone number")
    @Pattern(regexp = "(?=[+0-9() .-]*[0-9])[+0-9() .-]{7,25}", message = "Use a phone number of 7 to 25 characters")
    private String phone;

    public DoctorForm() {
    }

    public DoctorForm(Doctor doctor) {
        name = doctor.getName();
        specialisation = doctor.getSpecialisation();
        email = doctor.getEmail();
        phone = doctor.getPhone();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.strip();
    }

    public String getSpecialisation() {
        return specialisation;
    }

    public void setSpecialisation(String specialisation) {
        this.specialisation = specialisation == null ? null : specialisation.strip();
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
}
