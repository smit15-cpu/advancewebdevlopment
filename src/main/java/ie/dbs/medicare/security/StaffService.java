package ie.dbs.medicare.security;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.Doctor;
import ie.dbs.medicare.doctor.DoctorRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StaffService {
    private static final Logger log = LoggerFactory.getLogger(StaffService.class);
    private final StaffRepository accounts;
    private final DoctorRepository doctors;
    private final PasswordHasher passwords;
    private final String unknownAccountHash;

    public StaffService(StaffRepository accounts, DoctorRepository doctors, PasswordHasher passwords) {
        this.accounts = accounts;
        this.doctors = doctors;
        this.passwords = passwords;
        this.unknownAccountHash = passwords.hash(UUID.randomUUID().toString());
    }

    public Optional<StaffUser> authenticate(String username, String password) {
        if (username.length() > 50 || password.length() > 128 || password.isEmpty()) {
            return Optional.empty();
        }
        StaffAccount account = accounts.findByUsername(username.strip().toLowerCase(Locale.ROOT)).orElse(null);
        String hash = account == null ? unknownAccountHash : account.getPasswordHash();
        if (!passwords.matches(password, hash) || account == null) {
            return Optional.empty();
        }
        Long doctorId = account.getDoctor() == null ? null : account.getDoctor().getId();
        if (account.getRole() == StaffRole.DOCTOR && doctorId == null) {
            return Optional.empty();
        }
        return Optional.of(new StaffUser(account.getUsername(), account.getDisplayName(), account.getRole(), doctorId));
    }

    public List<StaffAccount> getAccounts() {
        return accounts.findAllByOrderByUsernameAsc();
    }

    @Transactional
    public void createAccount(String username, String displayName, String password, StaffRole role, Long doctorId) {
        username = username.strip().toLowerCase(Locale.ROOT);
        if (!username.matches("[a-z0-9][a-z0-9._-]{2,49}")) {
            throw new FormException("username", "Use 3 to 50 letters, numbers, dots, underscores or hyphens");
        }
        if (password.length() < 12 || password.length() > 128) {
            throw new FormException("password", "Use 12 to 128 characters");
        }
        if (accounts.existsByUsername(username)) {
            throw new FormException("username", "This username is already in use");
        }
        Doctor doctor = null;
        if (role == StaffRole.DOCTOR) {
            if (doctorId == null) {
                throw new FormException("doctorId", "Link the account to a doctor");
            }
            doctor = doctors.findByIdForUpdate(doctorId)
                    .orElseThrow(() -> new FormException("doctorId", "The selected doctor no longer exists"));
            if (accounts.existsByDoctorId(doctorId)) {
                throw new FormException("doctorId", "This doctor already has a staff account");
            }
        }
        accounts.save(new StaffAccount(username, displayName.strip(), passwords.hash(password), role, doctor));
        log.info("Created a staff account with role {}", role);
    }

    public boolean hasAccount(String username) {
        return accounts.existsByUsername(username);
    }
}
