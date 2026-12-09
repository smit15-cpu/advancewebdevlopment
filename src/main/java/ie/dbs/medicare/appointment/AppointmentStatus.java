package ie.dbs.medicare.appointment;

public enum AppointmentStatus {
    BOOKED("Booked"), COMPLETED("Completed"), CANCELLED("Cancelled");
    private final String label;
    AppointmentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
