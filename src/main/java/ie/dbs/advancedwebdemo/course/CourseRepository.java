package ie.dbs.advancedwebdemo.course;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CourseRepository
        extends JpaRepository<Course, Long> {

    List<Course> findByNameContainingIgnoreCase(String name);
}
