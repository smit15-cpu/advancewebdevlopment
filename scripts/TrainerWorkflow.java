import ie.dbs.advancedwebdemo.AdvancedwebdemoApplication;
import ie.dbs.advancedwebdemo.trainer.Trainer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Instant;
import java.util.Arrays;
import javax.sql.DataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Runs the college exercise against the application's real PostgreSQL database. */
public class TrainerWorkflow {
    private static final String NAME = "Sarah Kelly";
    private static final Path STATE = Path.of("target", "trainer-workflow-id.txt");

    public static void main(String[] args) throws Exception {
        Trainer created;
        String firstUrl;
        int initialCount;
        boolean resumed = false;

        // An available port avoids interfering with an application open in IntelliJ.
        try (var context = start()) {
            checkDatabase(context);
            firstUrl = baseUrl(context);
            RestClient client = RestClient.create(firstUrl);
            var beforeResponse = client.get().uri("/trainers").retrieve().toEntity(Trainer[].class);
            require(beforeResponse.getStatusCode().value() == 200, "Initial GET did not return HTTP 200");
            Trainer[] before = beforeResponse.getBody();
            require(before != null, "GET all returned no JSON array");
            initialCount = before.length;

            created = null;
            if (Files.exists(STATE)) {
                long savedId = Long.parseLong(Files.readString(STATE).trim());
                created = Arrays.stream(before).filter(t -> t.getId().equals(savedId)
                        && NAME.equals(t.getName()))
                        .findFirst().orElse(null);
                resumed = created != null;
            }
            if (created == null) {
                var response = client.post().uri("/trainers").contentType(MediaType.APPLICATION_JSON)
                        .body(new Trainer(NAME))
                        .retrieve().toEntity(Trainer.class);
                require(response.getStatusCode().value() == 201, "POST did not return HTTP 201");
                created = response.getBody();
                require(created != null && created.getId() != null, "POST returned no generated ID");
                // Save the ID immediately so a later retry does not repeat a successful POST.
                Files.writeString(STATE, created.getId().toString());
                System.out.println("WORKFLOW: POST returned HTTP 201, ID " + created.getId());
            } else {
                System.out.println("WORKFLOW: Reusing the previous successful POST, ID " + created.getId());
            }
            verifyGet(client, created);
            verifyRow(context, created);
        }

        // Closing and starting the entire application creates a fresh JPA context and connection pool.
        String restartUrl;
        try (var restarted = start()) {
            checkDatabase(restarted);
            restartUrl = baseUrl(restarted);
            verifyGet(RestClient.create(restartUrl), created);
            verifyRow(restarted, created);
        }

        String postObservation = resumed
                ? "Reused ID from the runner's previous successful HTTP 201 POST; no duplicate POST sent."
                : "HTTP 201 Created; returned ID " + created.getId() + ".";
        String report = """
                # Trainer CA: live PostgreSQL observations

                Completed at: %s

                Feature: create and retrieve personal trainers through the Java API.

                | Worksheet item | Observed result |
                | --- | --- |
                | Application startup | Both application starts succeeded with PostgreSQL. |
                | Entity / table | `Trainer` / `public.trainer` |
                | Primary key | `id`, `Long`, generated using `IDENTITY` |
                | Database | `advanced_web` on PostgreSQL |
                | GET-all URL | `%s/trainers` |
                | Initial GET | HTTP 200; %d existing trainer(s). |
                | POST URL | `%s/trainers` |
                | POST result | %s |
                | GET-by-ID URL | `%s/trainers/%d` |
                | GET after POST | HTTP 200; all returned fields matched; GET all included the trainer. |
                | PostgreSQL SELECT | `public.trainer` contained the same ID and name. |
                | Restart check | Passed: the same record was retrieved after closing and restarting Spring Boot. |
                | GET after restart | `%s/trainers/%d` returned HTTP 200 with the same fields. |

                Saved record: ID **%d**, **Sarah Kelly**. The current guide uses the id/name-only Trainer.

                The runner used an available HTTP port for each application start and stopped both
                instances when finished. The normal IntelliJ application still defaults to port 8080.
                Creation used HTTP POST through Controller -> Service -> JpaRepository -> Hibernate
                -> PostgreSQL. SQL was used only to read and compare the saved row, never to insert it.

                The row was checked through a direct PostgreSQL SELECT using JDBC. The pgAdmin
                interface itself was not operated. The equivalent Query Tool query in advanced_web is:

                ```sql
                SELECT id, name
                FROM public.trainer
                WHERE id = %d;
                ```

                Nothing was committed or pushed.
                """.formatted(Instant.now(), firstUrl, initialCount, firstUrl, postObservation,
                        firstUrl, created.getId(), restartUrl, created.getId(), created.getId(), created.getId());
        Files.writeString(Path.of("CA_TRAINER_RESULTS.md"), report);
        System.out.println("WORKFLOW PASSED: results saved in CA_TRAINER_RESULTS.md");
    }

    private static ConfigurableApplicationContext start() {
        return SpringApplication.run(AdvancedwebdemoApplication.class,
                "--server.port=0", "--spring.datasource.hikari.connection-timeout=5000");
    }

    private static String baseUrl(ConfigurableApplicationContext context) {
        return "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
    }

    private static void checkDatabase(ConfigurableApplicationContext context) throws Exception {
        try (Connection connection = context.getBean(DataSource.class).getConnection()) {
            require("PostgreSQL".equals(connection.getMetaData().getDatabaseProductName()),
                    "This exercise requires PostgreSQL");
            require("advanced_web".equals(connection.getCatalog()),
                    "The exercise must use the existing advanced_web database");
        }
    }

    private static void verifyGet(RestClient client, Trainer expected) {
        var lookup = client.get().uri("/trainers/{id}", expected.getId())
                .retrieve().toEntity(Trainer.class);
        require(lookup.getStatusCode().value() == 200, "GET by ID did not return HTTP 200");
        Trainer found = lookup.getBody();
        require(sameTrainer(expected, found), "GET by ID did not match the POST response");
        var collection = client.get().uri("/trainers").retrieve().toEntity(Trainer[].class);
        require(collection.getStatusCode().value() == 200, "GET all did not return HTTP 200");
        Trainer[] all = collection.getBody();
        require(all != null && Arrays.stream(all).anyMatch(t -> sameTrainer(expected, t)),
                "GET all did not contain the created trainer");
    }

    private static void verifyRow(ConfigurableApplicationContext context, Trainer expected) throws Exception {
        try (Connection connection = context.getBean(DataSource.class).getConnection();
             var statement = connection.prepareStatement(
                     "SELECT name FROM public.trainer WHERE id = ?")) {
            statement.setLong(1, expected.getId());
            try (var row = statement.executeQuery()) {
                require(row.next(), "PostgreSQL did not contain the created trainer");
                require(NAME.equals(row.getString("name")),
                        "PostgreSQL row did not match the submitted trainer");
            }
        }
    }

    private static boolean sameTrainer(Trainer expected, Trainer actual) {
        return actual != null && expected.getId().equals(actual.getId())
                && NAME.equals(actual.getName());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
