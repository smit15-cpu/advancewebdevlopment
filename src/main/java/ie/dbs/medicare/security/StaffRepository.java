package ie.dbs.medicare.security;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<StaffAccount, Long> {
    Optional<StaffAccount> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByRole(StaffRole role);
    boolean existsByDoctorId(Long doctorId);

    @EntityGraph(attributePaths = "doctor")
    List<StaffAccount> findAllByOrderByUsernameAsc();
}
