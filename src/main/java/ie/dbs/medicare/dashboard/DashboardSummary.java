package ie.dbs.medicare.dashboard;

import ie.dbs.medicare.appointment.Appointment;
import java.util.List;

public class DashboardSummary {
    private final long doctorCount;
    private final long patientCount;
    private final long todayCount;
    private final List<Appointment> upcoming;

    public DashboardSummary(long doctorCount, long patientCount, long todayCount,
                            List<Appointment> upcoming) {
        this.doctorCount = doctorCount;
        this.patientCount = patientCount;
        this.todayCount = todayCount;
        this.upcoming = upcoming;
    }

    public long getDoctorCount() {
        return doctorCount;
    }

    public long getPatientCount() {
        return patientCount;
    }

    public long getTodayCount() {
        return todayCount;
    }

    public List<Appointment> getUpcoming() {
        return upcoming;
    }
}
