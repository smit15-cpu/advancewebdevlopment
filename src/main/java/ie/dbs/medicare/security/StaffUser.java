package ie.dbs.medicare.security;

import java.io.Serializable;

public record StaffUser(String username, String displayName, StaffRole role, Long doctorId) implements Serializable {
    public boolean isAdmin() {
        return role == StaffRole.ADMIN;
    }

    public boolean isDoctor() {
        return role == StaffRole.DOCTOR;
    }

    public boolean isOffice() {
        return role == StaffRole.ADMIN || role == StaffRole.RECEPTION;
    }
}
