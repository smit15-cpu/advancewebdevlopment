package ie.dbs.advancedwebdemo.course;

import ie.dbs.advancedwebdemo.trainer.Trainer;
import ie.dbs.advancedwebdemo.trainer.TrainerRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CourseMvcTests {
    @Autowired private MockMvc mvc;
    @Autowired private CourseRepository courses;
    @Autowired private TrainerRepository trainers;
    @Autowired private EntityManager entityManager;
    private Trainer mary;
    private Trainer john;

    @BeforeEach
    void prepareTrainers() {
        mary = trainers.saveAndFlush(new Trainer("Mary Jones"));
        john = trainers.saveAndFlush(new Trainer("John Smith"));
    }

    @Test
    void listAndBeforePageRenderPersistedCourses() throws Exception {
        courses.saveAndFlush(new Course("Cyber Security", 20, mary));
        mvc.perform(get("/courses"))
                .andExpect(status().isOk()).andExpect(view().name("course/list"))
                .andExpect(content().string(containsString("Course Management")))
                .andExpect(content().string(containsString("Cyber Security")))
                .andExpect(content().string(containsString("Mary Jones")))
                .andExpect(content().string(containsString("20 places")))
                .andExpect(content().string(containsString("/css/style.css")));
        mvc.perform(get("/courses/before"))
                .andExpect(status().isOk()).andExpect(view().name("course/list-before"))
                .andExpect(content().string(containsString("Cyber Security")))
                .andExpect(content().string(not(containsString("/css/style.css"))));
    }

    @Test
    void createFormContainsTrainerOptionsAndStylesheet() throws Exception {
        mvc.perform(get("/courses/new"))
                .andExpect(status().isOk()).andExpect(view().name("course/form"))
                .andExpect(content().string(containsString("Mary Jones")))
                .andExpect(content().string(containsString("John Smith")))
                .andExpect(content().string(containsString("/css/style.css")));
    }

    @Test
    void createRedirectsAndSavesTheSelectedTrainer() throws Exception {
        mvc.perform(post("/courses").param("name", "New Course")
                        .param("capacity", "20").param("trainerId", mary.getId().toString()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/courses"));
        entityManager.flush();
        entityManager.clear();
        Course saved = courses.findAll().getFirst();
        assertThat(saved.getName()).isEqualTo("New Course");
        assertThat(saved.getCapacity()).isEqualTo(20);
        assertThat(saved.getTrainer().getId()).isEqualTo(mary.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "A", "AB"})
    void invalidNamesReturnFieldErrorsWithoutSaving(String name) throws Exception {
        mvc.perform(post("/courses").param("name", name)
                        .param("capacity", "20").param("trainerId", mary.getId().toString()))
                .andExpect(status().isOk()).andExpect(view().name("course/form"))
                .andExpect(model().attributeHasFieldErrors("courseForm", "name"))
                .andExpect(content().string(containsString("Mary Jones")));
        assertThat(courses.count()).isZero();
    }

    @Test
    void longNameIsRejected() throws Exception {
        mvc.perform(post("/courses").param("name", "A".repeat(101))
                        .param("capacity", "20").param("trainerId", mary.getId().toString()))
                .andExpect(model().attributeHasFieldErrors("courseForm", "name"));
        assertThat(courses.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "-1", "501", "not-a-number", "1.5"})
    void invalidCapacityIsRejected(String capacity) throws Exception {
        mvc.perform(post("/courses").param("name", "Valid Course")
                        .param("capacity", capacity).param("trainerId", mary.getId().toString()))
                .andExpect(status().isOk()).andExpect(view().name("course/form"))
                .andExpect(model().attributeHasFieldErrors("courseForm", "capacity"));
        assertThat(courses.count()).isZero();
    }

    @Test
    void missingAndUnknownTrainersAreRejected() throws Exception {
        for (String trainerId : new String[]{"", "999999"}) {
            mvc.perform(post("/courses").param("name", "Valid Course")
                            .param("capacity", "20").param("trainerId", trainerId))
                    .andExpect(status().isOk()).andExpect(view().name("course/form"))
                    .andExpect(model().attributeHasFieldErrors("courseForm", "trainerId"))
                    .andExpect(content().string(containsString("John Smith")));
        }
        assertThat(courses.count()).isZero();
    }

    @Test
    void editLoadsValuesAndUpdatePreservesTheExistingId() throws Exception {
        Course course = courses.saveAndFlush(new Course("Java Programming", 5, john));
        mvc.perform(get("/courses/{id}/edit", course.getId()))
                .andExpect(status().isOk()).andExpect(view().name("course/edit"))
                .andExpect(content().string(containsString("Java Programming")))
                .andExpect(content().string(containsString("/css/style.css")));
        mvc.perform(post("/courses/{id}", course.getId()).param("name", "Java Programming")
                        .param("capacity", "35").param("trainerId", mary.getId().toString()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/courses"));
        entityManager.flush();
        entityManager.clear();
        assertThat(courses.count()).isEqualTo(1);
        Course updated = courses.findById(course.getId()).orElseThrow();
        assertThat(updated.getCapacity()).isEqualTo(35);
        assertThat(updated.getTrainer().getId()).isEqualTo(mary.getId());
    }

    @Test
    void invalidUpdateKeepsDatabaseValuesAndTrainerOptions() throws Exception {
        Course course = courses.saveAndFlush(new Course("Original Course", 20, mary));
        mvc.perform(post("/courses/{id}", course.getId()).param("name", "")
                        .param("capacity", "30").param("trainerId", john.getId().toString()))
                .andExpect(view().name("course/edit"))
                .andExpect(model().attributeHasFieldErrors("courseForm", "name"))
                .andExpect(content().string(containsString("John Smith")));
        entityManager.clear();
        assertThat(courses.findById(course.getId()).orElseThrow().getName()).isEqualTo("Original Course");
        assertThat(courses.findById(course.getId()).orElseThrow().getCapacity()).isEqualTo(20);
    }

    @Test
    void unknownTrainerCannotChangeAnExistingCourse() throws Exception {
        Course course = courses.saveAndFlush(new Course("Original Course", 20, mary));
        mvc.perform(post("/courses/{id}", course.getId()).param("name", "Changed Course")
                        .param("capacity", "30").param("trainerId", "999999"))
                .andExpect(view().name("course/edit"))
                .andExpect(model().attributeHasFieldErrors("courseForm", "trainerId"));
        entityManager.clear();
        assertThat(courses.findById(course.getId()).orElseThrow().getName()).isEqualTo("Original Course");
    }

    @Test
    void deletionUsesPostAndKeepsTheTrainer() throws Exception {
        Course course = courses.saveAndFlush(new Course("Delete This Course", 20, mary));
        mvc.perform(get("/courses/{id}/delete", course.getId())).andExpect(status().isMethodNotAllowed());
        assertThat(courses.existsById(course.getId())).isTrue();
        mvc.perform(post("/courses/{id}/delete", course.getId()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/courses"));
        assertThat(courses.existsById(course.getId())).isFalse();
        assertThat(trainers.existsById(mary.getId())).isTrue();
    }

    @Test
    void unknownIdsRedirectGracefully() throws Exception {
        mvc.perform(get("/courses/999999/edit")).andExpect(redirectedUrl("/courses"));
        mvc.perform(post("/courses/999999").param("name", "Valid Course")
                        .param("capacity", "20").param("trainerId", mary.getId().toString()))
                .andExpect(redirectedUrl("/courses"));
        mvc.perform(post("/courses/999999/delete")).andExpect(redirectedUrl("/courses"));
    }

    @Test
    void searchIsCaseInsensitiveAndReturnsOnlyMatchingCourses() throws Exception {
        courses.saveAndFlush(new Course("Java Programming", 5, john));
        courses.saveAndFlush(new Course("Cyber Security", 20, mary));
        mvc.perform(get("/courses/search").param("name", "jAvA"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Java Programming")))
                .andExpect(content().string(not(containsString("Cyber Security"))));
    }

    @Test
    void emptyListAndSharedCssAreServed() throws Exception {
        mvc.perform(get("/courses"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("No courses found")));
        mvc.perform(get("/css/style.css"))
                .andExpect(status().isOk()).andExpect(content().string(containsString(".form-page")));
    }
}
