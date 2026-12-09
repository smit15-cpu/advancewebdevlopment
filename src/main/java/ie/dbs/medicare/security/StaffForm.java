package ie.dbs.medicare.security;

import jakarta.validation.constraints.*;

public class StaffForm {
    @NotBlank(message = "Enter a username")
    @Size(max = 50)
    private String username;

    @NotBlank(message = "Enter a display name")
    @Size(max = 100)
    private String displayName;

    @NotBlank(message = "Enter a password")
    @Size(min = 12, max = 128)
    private String password;

    @NotNull(message = "Select a role")
    private StaffRole role;

    @Positive
    private Long doctorId;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username == null ? null : username.strip();
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName == null ? null : displayName.strip();
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public StaffRole getRole() {
        return role;
    }

    public void setRole(StaffRole role) {
        this.role = role;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }
}
