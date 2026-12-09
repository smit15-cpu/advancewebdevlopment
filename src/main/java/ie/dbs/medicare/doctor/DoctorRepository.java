package ie.dbs.medicare.doctor;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    List<Doctor> findAllByOrderByNameAsc();
    @Query("""
        select record from Doctor record
        where locate(lower(:search), lower(record.name)) > 0
           or locate(lower(:search), lower(record.email)) > 0
           or locate(lower(:search), lower(record.specialisation)) > 0
        order by record.name asc, record.id asc
        """)
    List<Doctor> searchDirectory(@Param("search") String search);
    Optional<Doctor> findByEmailIgnoreCase(String email);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);
}
