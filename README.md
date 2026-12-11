# MediCare

MediCare is a Spring Boot and PostgreSQL web application for a small clinic. Reception staff register patients, manage bookings and coordinate with doctors. Doctors see their own schedule and record completed visits. Administrators maintain the directories and staff accounts.

## Run locally

1. Start PostgreSQL and connect to it in pgAdmin 4. The application's default URL is `jdbc:postgresql://localhost:5432/CA_WEB_DEVELOPMENT_DOCTOR`. Confirm the database name under **Databases**. If it does not exist, create it in pgAdmin. Set `DB_URL` to the exact name shown there if your database uses a different name or letter case.
2. Use **JDK 21 or later**. In IntelliJ, set the Project SDK and Maven runner JRE to the same JDK. On this machine the installed JDK is at `D:\javajdk`. The app uses that JDK's compiler and runs on Java 21 or later.
3. In IntelliJ, stop any running instance and run `MediCareApplication`. Keep your PostgreSQL password in the `DB_PASSWORD` environment variable in the run configuration. The app selects the `local` profile automatically when no profile is set. To start from PowerShell instead, use the commands below.

```powershell
$env:JAVA_HOME = 'D:\javajdk'
$env:DB_USERNAME = 'postgres'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'PostgreSQL password' -AsSecureString)).Password
.\mvnw.cmd spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080). If you already use port 8080, set `PORT` to a free port in the run configuration.

The first successful start with the `local` profile on the default loopback address adds fictional doctors, patients, appointments and staff accounts. Existing records stay in place. The fixture dates are chosen relative to the day of the first start. The general PostgreSQL configuration keeps records between restarts.

| Role | Username | Local password |
| --- | --- | --- |
| Administrator | `clinic.admin` | `MediCare-Admin25!` |
| Reception | `clinic.reception` | `MediCare-Desk25!` |
| Doctor | `clinic.doctor` | `MediCare-Doctor25!` |

The doctor account is linked to **Dr Aoife Byrne**. The local passwords are for the isolated classroom instance.

## Permissions

| Action | Administrator | Reception | Doctor |
| --- | --- | --- | --- |
| View clinic dashboard and diary | All appointments | All appointments | Assigned appointments |
| View the doctor directory | Yes | Yes | — |
| Add, edit or delete doctors | Yes | — | — |
| Register or edit patients | Yes | Yes | — |
| Delete patients | Yes | — | — |
| Book, reschedule or cancel appointments | Yes | Yes | — |
| Manage the cancellation waitlist and fill a slot | Yes | Yes | - |
| Mark a past or in-progress booking as completed | Yes | — | Assigned appointments |
| Permanently delete appointments or create staff accounts | Yes | — | — |

Appointments use fixed 30-minute slots on weekdays in Dublin local time. Each doctor and patient can have only one appointment at a given time. Cancellation releases the slot and keeps the entry in the diary. An appointment prevents deletion of its linked patient or doctor, and a linked staff login also prevents doctor deletion.

### Cancellation waitlist

1. As Reception or Administrator, open **Appointments** and select **Cancellation waitlist**. Add a patient with an earliest and latest start time in Dublin time, a reason for the visit, and an optional preferred doctor.
2. Cancel a future appointment and select **Find waitlist matches for this slot**. The page lists eligible patients in the order they joined. A patient with another booking at the same time is skipped.
3. Contact a matching patient and select **Confirm booking** once they accept. MediCare rechecks availability, saves a new appointment and removes that patient's request in the same transaction. The original cancellation remains in the diary.

Each patient can have one request at a time. Staff can remove requests that are expired or no longer needed. Removing a request also lets staff add a new one with updated availability.

## Request flow

```text
HTTP request
  -> Spring MVC controller
  -> transactional service
  -> Spring Data repository
  -> JPA
  -> Hibernate
  -> JDBC
  -> PostgreSQL
```

The feature packages follow the same controller, form, service, repository and entity structure. Thymeleaf renders server-side HTML. `Appointment` stores foreign keys to `Doctor` and `Patient`. A staff account with the Doctor role has a separate link to one doctor. Services apply scheduling, uniqueness and deletion rules. The appointment service locks the doctor and patient rows inside the booking transaction so simultaneous requests cannot both claim a slot.

Spring MVC validates form objects with Jakarta Bean Validation. Successful changes redirect to the list and use flash messages. The login uses a server-side session with a rotated ID, a 30-minute idle timeout and logout invalidation. An MVC interceptor checks role permissions and the session CSRF token. The doctor completion service also verifies the appointment belongs to that doctor. Passwords are stored as salted PBKDF2-HMAC-SHA256 hashes. The application logs record IDs and outcomes and shows user-friendly error pages.

## Testing and a walk-through

```powershell
.\mvnw.cmd test
```

The automated web tests use H2 in PostgreSQL compatibility mode and roll back their data. They exercise login, logout, CSRF, role and record-level access, form validation, searches, CRUD, scheduling conflicts and cancellation.

On 9 December 2026, the application compiled for Java 21 and all 15 integration tests passed using the available JUnit and Spring dependencies. The deployment schema was also loaded in a separate PostgreSQL 18 database. The automated test database covered web workflows, and PostgreSQL covered schema and constraint checks. The configured local PostgreSQL service was stopped, and a standard Maven build needs dependencies that were unavailable in the verification environment.

1. Sign in as Reception. Search for a patient, then add a patient and book a future appointment with Dr Aoife Byrne.
2. Try to book the same slot again. The form should show the conflict. Edit the existing booking to a different free slot, then cancel it. A new booking can use the cancelled slot.
3. Sign in as the doctor. Open **Appointments**, find a booked visit whose start time has passed and select **Mark complete**. The diary shows appointments assigned to Dr Aoife Byrne.
4. Sign in as Administrator. Create and edit an unlinked doctor or patient. Delete that record. For a linked record, the app explains why the delete is blocked.
5. In pgAdmin, open **Schemas → public → Tables** and inspect `doctors`, `patients`, `appointments` and `staff_accounts`. The staff table stores password hashes.

## Deploy outside the development machine

1. Create a separate PostgreSQL database for deployment. Execute `db/schema.sql` as the schema owner in pgAdmin or with `psql`. Configure a dedicated application role with read and write access to the five tables and usage on their identity sequences. When upgrading an existing deployment, run the schema script again and grant the application role access to `waitlist_entries` and its identity sequence.
2. Run `sh ./mvnw clean package` on macOS/Linux or `.\mvnw.cmd clean package` on Windows. The executable JAR is `target/medicare-0.0.1-SNAPSHOT.jar`.
3. Supply the following through the deployment platform's environment or secret settings.

| Setting | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `production` |
| `DB_URL` | PostgreSQL JDBC URL for the deployment database |
| `DB_USERNAME`, `DB_PASSWORD` | Credentials for the application role |
| `MEDICARE_ADMIN_USERNAME` | Initial administrator username, default `admin` |
| `MEDICARE_ADMIN_PASSWORD` | At least 12 characters. Required to create the initial administrator. |
| `PORT`, `SERVER_BIND_ADDRESS` | Defaults to `8080` and `127.0.0.1`. Bind as required by the hosting setup. |

Run `java -jar target/medicare-0.0.1-SNAPSHOT.jar` behind an HTTPS reverse proxy. Forward the original HTTPS scheme from the proxy and restrict direct access to the app port. The production profile validates the existing schema, requires secure session cookies and leaves the database free of the local classroom accounts. After the first successful start, remove `MEDICARE_ADMIN_PASSWORD` from the runtime environment and use **Staff accounts** in the app to create the other logins.

## Git history

`medicore.bundle` is a local Git archive containing the MediCare project and its recorded commits. Your current project folder is already usable. You only need the archive if you want to make a separate copy with that Git history. From the MediCare folder, `git clone .\medicore.bundle ..\medicore-git` creates a new folder called `medicore-git` beside this one. `git -C ..\medicore-git log --oneline` shows the commits in that copy. Both commands work locally.
