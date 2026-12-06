
package reviewsystem.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import reviewsystem.ReviewServer;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.infrastructure.migration.JsonToMysql;
import reviewsystem.service.AccountPaperServices;
import reviewsystem.service.KnowledgeService;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "REVIEW_SPRING_TEST_URL", matches = ".+")
class SpringWiringTest {
    @Test
    void connectsExistingServicesToMyBatisThroughSpring() throws Exception {
        String url = System.getenv("REVIEW_SPRING_TEST_URL");
        try (var connection = DriverManager.getConnection(url, System.getenv("REVIEW_DB_USER"),
                System.getenv("REVIEW_DB_PASSWORD"))) {
            new JsonToMysql().importData(connection, Path.of("data"));
        }
        try (var context = new SpringApplicationBuilder(ReviewServer.class).web(WebApplicationType.NONE)
                .properties("REVIEW_DB_URL=" + url).run()) {
            assertTrue(context.getBean(KnowledgeService.class).getById(5).isPresent());
            var papers = context.getBean(AccountPaperServices.class).forOwner(JsonToMysql.LEGACY_OWNER);
            assertEquals(1, papers.preview(QuestionType.FILL_BLANK, 1, Map.of()).actualCount());
            assertTrue(papers.getById(1).isPresent());
        }
    }
}
