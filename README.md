# MediCare

MediCare is a Spring Boot and PostgreSQL web application for small clinics to manage patient records, doctor schedules and appointments.

[GitHub repository](https://github.com/smit15-cpu/advancewebdevlopment)

## Features

- **Dashboard and clinic diary** show upcoming appointments, with search by patient or doctor and filters by appointment status.
- **Patient and doctor directories** let authorised staff search and maintain contact details and records.
- **Appointment management** lets staff book, reschedule, cancel and complete visits. Cancelled appointments stay in the diary and release their slots.
- **Cancellation waitlist** matches a freed slot to patients based on their availability and preferred doctor. Matches are shown in the order patients joined. When staff confirm a booking, MediCare checks the slot again and removes the patient’s waitlist request.
- **Staff accounts** provide role-based access for administrators, reception staff and doctors. The sign-in page includes a **Forgot your password?** section with clinic administrator contact details.

## Demo logins

These accounts are for the local demo environment.

| Role | Username | Password |
| --- | --- | --- |
| Administrator | `clinic.admin` | `MediCare-Admin25!` |
| Reception | `clinic.reception` | `MediCare-Desk25!` |
| Doctor | `clinic.doctor` | `MediCare-Doctor25!` |

## Permissions

| Action | Administrator | Reception | Doctor |
| --- | --- | --- | --- |
| View dashboard and appointments | Clinic-wide | Clinic-wide | Own appointments only |
| View the doctor directory | Yes | Yes | — |
| Add, edit or delete doctors | Yes | — | — |
| View, register or edit patients | Yes | Yes | — |
| Delete patients | Yes | — | — |
| Book, reschedule or cancel appointments | Yes | Yes | — |
| Manage the cancellation waitlist and fill a slot | Yes | Yes | — |
| Mark booked appointments as completed once they start | Yes | — | Own appointments only |
| Permanently delete appointments | Yes | — | — |
| View or create staff accounts | Yes | — | — |

## Validations

- **Patient and doctor records** require names, valid email addresses and phone numbers in the accepted format. Email addresses must be unique within each directory, and a patient’s date of birth cannot be in the future.
- **Bookings** require an existing doctor, an existing patient and a reason for the visit. New or rescheduled appointments must be in the future and start on a weekday at a 30-minute interval from 09:00 to 16:30 Dublin time. A doctor or patient cannot be double-booked.
- **Appointment status** follows booking rules. An appointment can be completed only after its start time has arrived. Cancelled appointments cannot be marked complete, and completed appointments keep their status.
- **Waitlist requests** are limited to one per patient. The latest acceptable start must be in the future and on or after the earliest acceptable start. A replacement booking must match the request and pass the normal booking checks.
- **Staff accounts** require a unique username and a password of 12 to 128 characters. Each doctor account must be linked to a doctor, and each doctor can have only one staff account.
- **Record deletion** is blocked when appointment records, waitlist requests or a linked staff account still reference the patient or doctor.
