
package reviewsystem.infrastructure.mybatis;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reviewsystem.domain.model.*;
import reviewsystem.infrastructure.migration.JsonToMysql;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "REVIEW_MAPPER_TEST_URL", matches = ".+")
class MyBatisPersistenceTest {
    @Test
    void mapsRealDataAndRoundTripsOwnerScopedAggregates() throws Exception {
        var source = new UnpooledDataSource("com.mysql.cj.jdbc.Driver", System.getenv("REVIEW_MAPPER_TEST_URL"),
                System.getenv("REVIEW_DB_USER"), System.getenv("REVIEW_DB_PASSWORD"));
        try (var connection = source.getConnection()) {
            new JsonToMysql().importData(connection, Path.of("data"));
        }
        var configuration = new Configuration(new Environment("test", new JdbcTransactionFactory(), source));
        configuration.setCacheEnabled(false);
        configuration.addMapper(ReviewMapper.class);
        var factory = new SqlSessionFactoryBuilder().build(configuration);

        try (var session = factory.openSession()) {
            var mapper = session.getMapper(ReviewMapper.class);
            var store = new MyBatisWorkspaceStore(mapper);
            var knowledge = new MyBatisKnowledgeRepository(mapper);
            var questions = new MyBatisQuestionRepository(mapper);
            var legacy = new MyBatisPaperRepository(mapper, JsonToMysql.LEGACY_OWNER);
            assertEquals(7, knowledge.findBySubject("数据结构").size());
            assertEquals(5, questions.findAll().size());
            assertEquals(Map.of(1, 2.0), store.result(JsonToMysql.LEGACY_OWNER, 1).orElseThrow().scoresByQuestionNumber());
            assertTrue(store.result(JsonToMysql.LEGACY_OWNER, 2).orElseThrow().scoresByQuestionNumber().isEmpty());

            store.createAccount("mapper_demo", "test-fixture");
            var user = new MyBatisPaperRepository(mapper, "mapper_demo");
            assertTrue(user.findById(1).isEmpty());
            var original = legacy.findById(1).orElseThrow();
            user.insert(original);
            assertEquals(original, user.findById(1).orElseThrow());
            store.saveResult("mapper_demo", new GradingResult(1, 0, 2, 0, 0, Map.of(1, 0.0)));
            assertEquals(List.of(1), store.gradedIds("mapper_demo"));
            var settings = new PracticeSettings(1, 2, 0, 33, List.of("数据结构"), true);
            store.saveSettings("mapper_demo", PracticeSettings.defaults());
            store.saveSettings("mapper_demo", settings);
            assertEquals(settings, store.settings("mapper_demo"));

            var choice = Question.createChoice(101, 5, "题干", "A", null,
                    true, true, 2, Map.of("A", "答案", "B", "干扰项"));
            questions.insert(choice);
            assertEquals(choice.getOptions(), questions.findById(101).orElseThrow().getOptions());
            questions.update(choice.withActive(false));
            assertFalse(questions.findById(101).orElseThrow().getActive());
            session.commit();
        }
        try (var session = factory.openSession()) {
            var mapper = session.getMapper(ReviewMapper.class);
            assertEquals(2, new MyBatisWorkspaceStore(mapper).nextPaperId("mapper_demo"));
            assertTrue(new MyBatisPaperRepository(mapper, "mapper_demo").findById(1).isPresent());
        }
    }
}
