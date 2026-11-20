import ie.dbs.advancedwebdemo.AdvancedwebdemoApplication;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Exercises the guide's browser forms using real HTTP and PostgreSQL. */
public class CourseWorkflow {
    private static HttpClient HTTP;

    public static void main(String[] args) throws Exception {
        long courseId;
        long trainerId;
        String name = "CRUD Verification " + System.currentTimeMillis();
        String firstUrl;
        Path evidence = Files.createDirectories(Path.of("target", "course-live-evidence"));

        try (var context = start(); Connection connection = connection(context)) {
            firstUrl = baseUrl(context);
            require("advanced_web".equals(connection.getCatalog()), "Expected advanced_web database");
            require("PostgreSQL".equals(connection.getMetaData().getDatabaseProductName()), "Expected PostgreSQL");
            verifySampleData(connection);
            HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
            trainerId = scalar(connection, "SELECT id FROM trainer WHERE name = 'Mary Jones' ORDER BY id LIMIT 1");
            long countBefore = scalar(connection, "SELECT count(*) FROM course");

            savePage(firstUrl, "/courses/before", evidence.resolve("before.html"));
            savePage(firstUrl, "/courses", evidence.resolve("after.html"));
            savePage(firstUrl, "/courses/new", evidence.resolve("create.html"));
            require(get(firstUrl, "/css/style.css").statusCode() == 200, "Stylesheet is not served");

            checkRedirect(post(firstUrl, "/courses", form(name, "20", trainerId)));
            try (var query = connection.prepareStatement("SELECT id FROM course WHERE name = ?")) {
                query.setString(1, name);
                try (var rows = query.executeQuery()) {
                    require(rows.next(), "POST did not save the course in PostgreSQL");
                    courseId = rows.getLong(1);
                    require(!rows.next(), "POST created duplicate course rows");
                }
            }
            require(scalar(connection, "SELECT count(*) FROM course") == countBefore + 1, "Unexpected course count");
            savePage(firstUrl, "/courses/" + courseId + "/edit", evidence.resolve("edit.html"));
            checkRedirect(post(firstUrl, "/courses/" + courseId, form(name, "35", trainerId)));
            require(scalar(connection, "SELECT capacity FROM course WHERE id = " + courseId) == 35,
                    "Update did not change the existing row");
            require(scalar(connection, "SELECT count(*) FROM course") == countBefore + 1,
                    "Update inserted a duplicate row");

            invalid(post(firstUrl, "/courses", form("", "20", trainerId)), "Course name is required");
            invalid(post(firstUrl, "/courses", form("   ", "20", trainerId)), "Course name is required");
            invalid(post(firstUrl, "/courses", form("AB", "20", trainerId)), "between 3 and 100");
            invalid(post(firstUrl, "/courses", form("Valid Course", "0", trainerId)), "at least 1");
            invalid(post(firstUrl, "/courses", form("Valid Course", "501", trainerId)), "cannot exceed 500");
            invalid(post(firstUrl, "/courses", "name=Valid+Course&capacity=20&trainerId="), "trainer must be selected");
            invalid(post(firstUrl, "/courses", form("Valid Course", "20", Long.MAX_VALUE)), "does not exist");
            invalid(post(firstUrl, "/courses/" + courseId, form("", "20", trainerId)), "Course name is required");
            require(scalar(connection, "SELECT capacity FROM course WHERE id = " + courseId) == 35,
                    "Invalid update changed the database");
            require(scalar(connection, "SELECT count(*) FROM course") == countBefore + 1,
                    "Invalid requests saved data");
            require(get(firstUrl, "/courses/search?name=jAvA").body().contains("Java Programming"), "Search failed");
            checkRedirect(get(firstUrl, "/courses/9223372036854775807/edit"));
            require(get(firstUrl, "/courses/" + courseId + "/delete").statusCode() == 405,
                    "Deletion must not use GET");
        }

        // Fresh application and JPA connection pool, reading the actual PostgreSQL row.
        try (var restarted = start(); Connection connection = connection(restarted)) {
            String url = baseUrl(restarted);
            require(scalar(connection, "SELECT capacity FROM course WHERE id = " + courseId) == 35,
                    "Created/updated course did not survive restart");
            require(get(url, "/courses/" + courseId + "/edit").body().contains(name), "Course missing after restart");
            checkRedirect(post(url, "/courses/" + courseId + "/delete", ""));
            require(scalar(connection, "SELECT count(*) FROM course WHERE id = " + courseId) == 0, "Delete failed");
            require(scalar(connection, "SELECT count(*) FROM trainer WHERE id = " + trainerId) == 1,
                    "Deleting a course also deleted its trainer");
        }
        try (var restartedAgain = start(); Connection connection = connection(restartedAgain)) {
            require(scalar(connection, "SELECT count(*) FROM course WHERE id = " + courseId) == 0,
                    "Deleted course reappeared after restart");
            verifySampleData(connection);
        }

        Files.writeString(Path.of("COURSE_PRACTICAL_RESULTS.md"), """
                # Course practical: live PostgreSQL verification

                Completed: %s

                - Database: **advanced_web**, verified through JDBC.
                - BEFORE, AFTER, Create and Edit HTML pages returned HTTP 200.
                - Shared `/css/style.css` returned HTTP 200.
                - Mary Jones and John Smith and the three guide courses were verified by SQL JOIN.
                - Browser-form POST created course ID **%d** and redirected to `/courses`.
                - Update retained that ID, changed capacity to 35, and did not add a duplicate.
                - Blank, whitespace-only and short names, invalid capacities, missing/unknown trainers,
                  and an invalid update displayed errors without changing the database.
                - Case-insensitive search worked. Unknown IDs redirected to the list.
                - GET deletion was rejected with HTTP 405.
                - The updated course remained after restarting Spring Boot.
                - POST deletion removed the test course and retained its Trainer.
                - Another restart confirmed the deletion remained.

                Initial runner URL: `%s/courses`. Temporary server instances were stopped.
                Normal IntelliJ runs use `http://localhost:8080/courses`.
                Rendered HTML evidence is in ignored `target/course-live-evidence/`.
                This runner queried PostgreSQL directly; it did not operate the pgAdmin interface
                or capture browser screenshots. The temporary verification course was deleted;
                the guide's example courses and other existing data were retained.

                Nothing was committed or pushed.
                """.formatted(Instant.now(), courseId, firstUrl));
        System.out.println("COURSE WORKFLOW PASSED: COURSE_PRACTICAL_RESULTS.md");
    }

    private static ConfigurableApplicationContext start() {
        return SpringApplication.run(AdvancedwebdemoApplication.class,
                "--server.port=0", "--spring.datasource.hikari.connection-timeout=5000");
    }

    private static Connection connection(ConfigurableApplicationContext context) throws Exception {
        return context.getBean(DataSource.class).getConnection();
    }

    private static String baseUrl(ConfigurableApplicationContext context) {
        return "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
    }

    private static HttpResponse<String> get(String baseUrl, String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String baseUrl, String path, String body) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String form(String name, String capacity, long trainerId) {
        return "name=" + URLEncoder.encode(name, StandardCharsets.UTF_8)
                + "&capacity=" + capacity + "&trainerId=" + trainerId;
    }

    private static void checkRedirect(HttpResponse<String> response) {
        require(response.statusCode() == 302 || response.statusCode() == 303, "Expected redirect after POST or missing ID");
        require(response.headers().firstValue("Location").orElse("").endsWith("/courses"), "Incorrect redirect");
    }

    private static void invalid(HttpResponse<String> response, String message) {
        require(response.statusCode() == 200 && response.body().contains(message), "Expected validation message: " + message);
    }

    private static void savePage(String baseUrl, String url, Path file) throws Exception {
        var response = get(baseUrl, url);
        require(response.statusCode() == 200, "Page failed: " + url);
        Files.writeString(file, response.body());
    }

    private static long scalar(Connection connection, String sql) throws Exception {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            require(rows.next(), "Query returned no rows: " + sql);
            return rows.getLong(1);
        }
    }

    private static void verifySampleData(Connection connection) throws Exception {
        String sql = "SELECT count(*) FROM course c JOIN trainer t ON t.id = c.trainer_id WHERE "
                + "(c.name = 'Cyber Security' AND c.capacity = 20 AND t.name = 'Mary Jones') OR "
                + "(c.name = 'Advanced Web Development' AND c.capacity = 30 AND t.name = 'Mary Jones') OR "
                + "(c.name = 'Java Programming' AND c.capacity = 5 AND t.name = 'John Smith')";
        require(scalar(connection, sql) >= 3, "The three sample courses do not match the guide");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
