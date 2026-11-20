package ie.dbs.advancedwebdemo.course;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// Keep JSON requests separate from the guide's /courses HTML routes.
@RestController
@RequestMapping("/api/courses")
public class CourseRestController {
    private final CourseService courseService;

    public CourseRestController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<Course> getCourses() {
        return courseService.getCourses();
    }

    @GetMapping("/{id}")
    public Course getCourseById(@PathVariable Long id) {
        Course course = courseService.getCourseById(id);
        if (course == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found");
        return course;
    }

    @PostMapping
    public ResponseEntity<Course> createCourse(@Valid @RequestBody CourseForm form) {
        Course course = courseService.createCourse(form);
        if (course == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected trainer does not exist");
        return ResponseEntity.created(URI.create("/api/courses/" + course.getId())).body(course);
    }
}
