package ie.dbs.medicare.security;

public enum StaffRole {
    ADMIN("Administrator"), RECEPTION("Reception"), DOCTOR("Doctor");

    private final String label;

    StaffRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
