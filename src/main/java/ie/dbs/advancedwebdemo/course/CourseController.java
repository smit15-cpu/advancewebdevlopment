package ie.dbs.advancedwebdemo.course;

import ie.dbs.advancedwebdemo.trainer.TrainerRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/courses")
public class CourseController {

    private final CourseService courseService;
    private final TrainerRepository trainerRepository;

    public CourseController(CourseService courseService,
                            TrainerRepository trainerRepository) {
        this.courseService = courseService;
        this.trainerRepository = trainerRepository;
    }

    @GetMapping
    public String listCourses(Model model) {
        model.addAttribute("courses", courseService.getCourses());
        return "course/list";
    }

    @GetMapping("/before")
    public String listCoursesBefore(Model model) {
        model.addAttribute("courses", courseService.getCourses());
        return "course/list-before";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("courseForm", new CourseForm());
        model.addAttribute("trainers", trainerRepository.findAll());
        return "course/form";
    }

    @PostMapping
    public String createCourse(
            @Valid @ModelAttribute("courseForm") CourseForm courseForm,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            model.addAttribute("trainers", trainerRepository.findAll());
            return "course/form";
        }

        Course savedCourse = courseService.createCourse(courseForm);
        if (savedCourse == null) {
            bindingResult.rejectValue("trainerId", "trainer.invalid",
                    "The selected trainer does not exist");
            model.addAttribute("trainers", trainerRepository.findAll());
            return "course/form";
        }
        return "redirect:/courses";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        Course course = courseService.getCourseById(id);
        if (course == null) return "redirect:/courses";

        Long trainerId = course.getTrainer() == null
                ? null : course.getTrainer().getId();
        CourseForm courseForm = new CourseForm(
                course.getName(), course.getCapacity(), trainerId);

        model.addAttribute("courseForm", courseForm);
        model.addAttribute("courseId", id);
        model.addAttribute("trainers", trainerRepository.findAll());
        return "course/edit";
    }

    @PostMapping("/{id}")
    public String updateCourse(
            @PathVariable Long id,
            @Valid @ModelAttribute("courseForm") CourseForm courseForm,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            model.addAttribute("courseId", id);
            model.addAttribute("trainers", trainerRepository.findAll());
            return "course/edit";
        }

        Course updatedCourse = courseService.updateCourse(id, courseForm);
        if (updatedCourse == null) {
            if (courseService.getCourseById(id) == null) {
                return "redirect:/courses";
            }
            bindingResult.rejectValue("trainerId", "trainer.invalid",
                    "The selected trainer does not exist");
            model.addAttribute("courseId", id);
            model.addAttribute("trainers", trainerRepository.findAll());
            return "course/edit";
        }
        return "redirect:/courses";
    }

    @PostMapping("/{id}/delete")
    public String deleteCourse(@PathVariable Long id) {
        courseService.deleteCourse(id);
        return "redirect:/courses";
    }

    @GetMapping("/search")
    public String searchCourses(@RequestParam String name, Model model) {
        model.addAttribute("courses", courseService.searchCourses(name));
        model.addAttribute("searchName", name);
        return "course/list";
    }
}
