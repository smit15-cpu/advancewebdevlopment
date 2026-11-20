package ie.dbs.advancedwebdemo.trainer;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TrainerPageController {
    private final TrainerService trainerService;

    public TrainerPageController(TrainerService trainerService) {
        this.trainerService = trainerService;
    }

    @GetMapping("/trainers/list")
    public String listTrainers(Model model) {
        model.addAttribute("trainers", trainerService.getTrainers());
        return "trainer/list";
    }
}
