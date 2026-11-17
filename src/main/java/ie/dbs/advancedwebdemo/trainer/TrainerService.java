package ie.dbs.advancedwebdemo.trainer;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TrainerService {
    private final TrainerRepository trainerRepository;

    public TrainerService(TrainerRepository trainerRepository) {
        this.trainerRepository = trainerRepository;
    }

    public List<Trainer> getTrainers() {
        return trainerRepository.findAll();
    }

    public Trainer getTrainerById(Long id) {
        return trainerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trainer not found"));
    }

    public Trainer createTrainer(Trainer trainer) {
        if (trainer.getId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Do not supply an ID when creating a trainer");
        }
        if (trainer.getName() == null || trainer.getName().isBlank()
                || trainer.getSpecialisation() == null || trainer.getSpecialisation().isBlank()
                || trainer.getYearsOfExperience() == null || trainer.getYearsOfExperience() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Name, specialisation and non-negative years of experience are required");
        }
        return trainerRepository.save(trainer);
    }
}
