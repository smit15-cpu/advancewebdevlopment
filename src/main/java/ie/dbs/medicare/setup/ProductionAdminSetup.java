package ie.dbs.medicare.setup;

import ie.dbs.medicare.security.StaffRepository;
import ie.dbs.medicare.security.StaffRole;
import ie.dbs.medicare.security.StaffService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("production")
public class ProductionAdminSetup implements ApplicationRunner {
    private final StaffRepository accounts;
    private final StaffService staff;
    private final String username;
    private final String password;

    public ProductionAdminSetup(StaffRepository accounts, StaffService staff,
                                @Value("${MEDICARE_ADMIN_USERNAME:admin}") String username,
                                @Value("${MEDICARE_ADMIN_PASSWORD:}") String password) {
        this.accounts = accounts;
        this.staff = staff;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (accounts.existsByRole(StaffRole.ADMIN)) {
            return;
        }
        if (password.isBlank()) {
            throw new IllegalStateException("Set MEDICARE_ADMIN_PASSWORD to create the initial administrator");
        }
        staff.createAccount(username, "Clinic Administrator", password, StaffRole.ADMIN, null);
    }
}
