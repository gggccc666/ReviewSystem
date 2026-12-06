
package reviewsystem.infrastructure.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "REVIEW_IMPORT_TEST_URL", matches = ".+")
class JsonToMysqlIntegrationTest {
    @Test
    void importsRealLegacyDataAndPreservesOriginalRowsOnDuplicateImport() throws Exception {
        try (Connection db = connect()) {
            new JsonToMysql().importData(db, Path.of("data"));
        }
        try (Connection db = connect()) {
            assertThrows(SQLException.class, () -> new JsonToMysql().importData(db, Path.of("data")));
        }
        try (Connection db = connect(); var statement = db.createStatement()) {
            try (var rows = statement.executeQuery("""
                    SELECT g.paper_id, COUNT(s.question_number) AS detail_count
                    FROM grading_result g LEFT JOIN grading_score s USING (owner, paper_id)
                    WHERE g.owner = '@legacy' GROUP BY g.paper_id ORDER BY g.paper_id
                    """)) {
                assertTrue(rows.next());
                assertEquals(1, rows.getInt("paper_id"));
                assertEquals(1, rows.getInt("detail_count"));
                assertTrue(rows.next());
                assertEquals(2, rows.getInt("paper_id"));
                assertEquals(0, rows.getInt("detail_count"));
                assertFalse(rows.next());
            }
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO paper VALUES ('nonexistent', 1)"));
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(System.getenv("REVIEW_IMPORT_TEST_URL"),
                System.getenv("REVIEW_DB_USER"), System.getenv("REVIEW_DB_PASSWORD"));
    }
}
