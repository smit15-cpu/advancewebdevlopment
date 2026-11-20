package ie.dbs.advancedwebdemo.trainer;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainerRepository
        extends JpaRepository<Trainer, Long> {
}
