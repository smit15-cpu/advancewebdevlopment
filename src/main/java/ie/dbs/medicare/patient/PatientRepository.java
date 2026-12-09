package ie.dbs.medicare.patient;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    List<Patient> findAllByOrderByNameAsc();
    @Query("""
        select record from Patient record
        where locate(lower(:search), lower(record.name)) > 0
           or locate(lower(:search), lower(record.email)) > 0
        order by record.name asc, record.id asc
        """)
    List<Patient> searchDirectory(@Param("search") String search);
    Optional<Patient> findByEmailIgnoreCase(String email);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patient p where p.id = :id")
    Optional<Patient> findByIdForUpdate(@Param("id") Long id);
}
