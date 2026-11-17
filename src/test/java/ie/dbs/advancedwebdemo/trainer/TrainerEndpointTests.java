package ie.dbs.advancedwebdemo.trainer;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TrainerEndpointTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainerRepository trainerRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void emptyDatabaseReturnsEmptyList() throws Exception {
        mockMvc.perform(get("/trainers"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createdTrainerIsStoredAndCanBeRetrieved() throws Exception {
        mockMvc.perform(post("/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alex Murphy","specialisation":"Strength training","yearsOfExperience":5}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Alex Murphy"));

        // Read again from the database, rather than from JPA's in-memory entity cache.
        entityManager.flush();
        entityManager.clear();
        assertThat(trainerRepository.count()).isEqualTo(1);
        Trainer savedTrainer = trainerRepository.findAll().getFirst();

        mockMvc.perform(get("/trainers/{id}", savedTrainer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alex Murphy"))
                .andExpect(jsonPath("$.specialisation").value("Strength training"))
                .andExpect(jsonPath("$.yearsOfExperience").value(5));

        mockMvc.perform(get("/trainers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(savedTrainer.getId().intValue()));
    }

    @Test
    void unknownTrainerReturnsNotFound() throws Exception {
        mockMvc.perform(get("/trainers/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidTrainerIsNotSaved() throws Exception {
        mockMvc.perform(post("/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","specialisation":"Fitness","yearsOfExperience":-1}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(trainerRepository.count()).isZero();
    }

    @Test
    void suppliedIdCannotOverwriteAnExistingTrainer() throws Exception {
        Trainer existing = trainerRepository.saveAndFlush(new Trainer("Original Trainer", "Fitness", 3));
        mockMvc.perform(post("/trainers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":%d,"name":"Changed","specialisation":"Fitness","yearsOfExperience":4}
                                """.formatted(existing.getId())))
                .andExpect(status().isBadRequest());
        entityManager.clear();
        assertThat(trainerRepository.findById(existing.getId()).orElseThrow().getName())
                .isEqualTo("Original Trainer");
    }
}
