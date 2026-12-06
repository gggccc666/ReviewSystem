
package reviewsystem.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import reviewsystem.ReviewServer;
import reviewsystem.infrastructure.migration.JsonToMysql;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "REVIEW_API_TEST_URL", matches = ".+")
class ReviewApiIntegrationTest {
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void validatesPreservesSnapshotsRollsBackAndSeparatesAccounts() throws Exception {
        String url = System.getenv("REVIEW_API_TEST_URL");
        try (var connection = connect(url)) {
            new JsonToMysql().importData(connection, Path.of("data"));
        }

        try (var context = new SpringApplicationBuilder(ReviewServer.class)
                .properties("REVIEW_DB_URL=" + url, "server.port=0").run()) {
            int port = ((ServletWebServerApplicationContext) context).getWebServer().getPort();
            var anonymous = new Client(port);
            anonymous.status("GET", "/me", null, 401);
            var alice = new Client(port);
            var bob = new Client(port);
            alice.registerAndLogin("api_alice");
            bob.registerAndLogin("api_bob");

            var question = new LinkedHashMap<String, Object>(Map.of(
                    "id", 101, "knowledgePointId", 5, "type", "CHOICE", "stem", "快照题",
                    "answer", "A", "options", Map.of("A", "对", "B", "错"),
                    "directKnowledge", true, "defaultScore", 2, "explanation", "快照解析"));
            alice.status("POST", "/questions", Map.of("id", 0), 400);
            alice.status("POST", "/questions", question, 201);
            alice.status("PUT", "/practice-settings", Map.of("choice", 1, "fillBlank", 0, "subjective", 1,
                    "reviewPercent", 50, "subjects", java.util.List.of(), "rotate", false), 204);
            String token = alice.status("POST", "/paper-previews", Map.of(), 200).path("previewToken").asText();
            execute(url, """
                    CREATE TRIGGER reject_test_snapshot BEFORE INSERT ON paper_question
                    FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'integration rollback'
                    """);
            try {
                alice.status("POST", "/papers", Map.of("previewToken", token), 503);
                alice.status("GET", "/papers/1", null, 404);
            } finally {
                execute(url, "DROP TRIGGER reject_test_snapshot");
            }
            var paper = alice.status("POST", "/papers", Map.of("previewToken", token), 201);
            assertEquals(2, paper.path("questions").size());
            assertFalse(paper.path("questions").get(0).has("answer"));
            alice.status("POST", "/papers", Map.of("previewToken", token), 409);
            bob.status("GET", "/papers/1", null, 404);
            assertTrue(alice.call("GET", "/papers/1/exports/submission.txt", null).body().contains("PaperID: 1"));

            question.put("answer", "B");
            alice.status("PUT", "/questions/101", question, 200);
            var answers = Map.of("1", "a", "2", "");
            var draft = alice.status("POST", "/papers/1/grading-preview", Map.of("answers", answers), 200);
            assertEquals("快照解析", draft.path("questions").get(0).path("explanation").asText());
            assertEquals(2, draft.path("questions").get(0).path("earned").asDouble());
            alice.status("POST", "/papers/1/result", Map.of("answers", answers, "selfScores", Map.of("2", -1)), 400);

            // 人为让逐题 INSERT 失败，证明同一事务的总分 INSERT 也会撤销。
            execute(url, """
                    CREATE TRIGGER reject_test_score BEFORE INSERT ON grading_score
                    FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'integration rollback'
                    """);
            var input = Map.of("answers", answers, "selfScores", Map.of("2", 0));
            try {
                assertTrue(alice.call("POST", "/papers/1/result", input).statusCode() >= 400);
                alice.status("GET", "/papers/1/result", null, 404);
            } finally {
                execute(url, "DROP TRIGGER reject_test_score");
            }

            var first = CompletableFuture.supplyAsync(() -> alice.status("POST", "/papers/1/result", input, 200));
            var second = CompletableFuture.supplyAsync(() -> alice.status("POST", "/papers/1/result", input, 200));
            JsonNode saved = first.join();
            assertEquals(saved, second.join());
            assertEquals(2, saved.path("objectiveEarned").asDouble());
            assertTrue(alice.status("GET", "/me", null, 200).path("weakness").size() > 0);
            assertTrue(bob.status("GET", "/me", null, 200).path("weakness").isEmpty());
            assertTrue(bob.status("GET", "/legacy/papers/2/result", null, 200)
                    .path("result").path("scoresByQuestionNumber").isEmpty());

            var anotherAlice = new Client(port);
            anotherAlice.login("api_alice");
            String nextA = alice.status("POST", "/paper-previews", Map.of(), 200).path("previewToken").asText();
            String nextB = anotherAlice.status("POST", "/paper-previews", Map.of(), 200).path("previewToken").asText();
            var confirmA = CompletableFuture.supplyAsync(() ->
                    alice.call("POST", "/papers", Map.of("previewToken", nextA)).statusCode());
            var confirmB = CompletableFuture.supplyAsync(() ->
                    anotherAlice.call("POST", "/papers", Map.of("previewToken", nextB)).statusCode());
            assertEquals(java.util.Set.of(201, 409), java.util.Set.copyOf(java.util.List.of(confirmA.join(), confirmB.join())));
            alice.status("GET", "/papers/2", null, 200);
            alice.status("GET", "/papers/3", null, 404);

            alice.status("DELETE", "/session", null, 204);
            alice.status("GET", "/me", null, 401);
            alice.login("api_alice");
            assertEquals(saved, alice.status("GET", "/papers/1/result", null, 200).path("result"));
        }
    }

    private Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, System.getenv("REVIEW_DB_USER"), System.getenv("REVIEW_DB_PASSWORD"));
    }

    private void execute(String url, String sql) throws SQLException {
        try (var connection = connect(url); var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private final class Client {
        private final int port;
        private String cookie;

        private Client(int port) {
            this.port = port;
        }

        void registerAndLogin(String name) {
            status("POST", "/accounts", Map.of("username", name, "password", "integration-only"), 201);
            login(name);
        }

        void login(String name) {
            status("POST", "/session", Map.of("username", name, "password", "integration-only"), 200);
        }

        JsonNode status(String method, String path, Object payload, int code) {
            var response = call(method, path, payload);
            assertEquals(code, response.statusCode(), response.body());
            try {
                return json.readTree(response.body());
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
        }

        HttpResponse<String> call(String method, String path, Object payload) {
            try {
                var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
                        .header("X-Review-Request", "1");
                if (cookie != null) {
                    builder.header("Cookie", cookie);
                }
                if (payload != null) {
                    builder.header("Content-Type", "application/json");
                }
                var response = http.send(builder.method(method, payload == null ? HttpRequest.BodyPublishers.noBody()
                                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build(),
                        HttpResponse.BodyHandlers.ofString());
                response.headers().firstValue("Set-Cookie").ifPresent(value -> cookie = value.split(";", 2)[0]);
                return response;
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
    }
}
