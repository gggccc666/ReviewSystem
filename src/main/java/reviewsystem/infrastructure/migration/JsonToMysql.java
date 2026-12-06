
package reviewsystem.infrastructure.migration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import reviewsystem.domain.model.*;
import reviewsystem.infrastructure.json.KnowledgePointJsonReader;
import reviewsystem.infrastructure.json.QuestionJsonReader;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.JsonGradingResultRepository;
import reviewsystem.service.LocalAccountService;
import reviewsystem.service.QuestionBankValidator;
import reviewsystem.service.StatisticsService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;

public final class JsonToMysql {
    public static final String LEGACY_OWNER = "@legacy";
    private final ObjectMapper json = new ObjectMapper();

    public static void main(String[] args) throws IOException, SQLException {
        if (args.length > 1) {
            throw new IllegalArgumentException("用法：JsonToMysql [旧版 data 目录]");
        }
        try (var connection = DriverManager.getConnection(requiredEnv("REVIEW_DB_URL"),
                requiredEnv("REVIEW_DB_USER"), requiredEnv("REVIEW_DB_PASSWORD"))) {
            new JsonToMysql().importData(connection, Path.of(args.length == 0 ? "data" : args[0]));
        }
        System.out.println("迁移成功");
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null) {
            throw new IllegalArgumentException("缺少环境变量 " + name);
        }
        return value;
    }

    public void importData(Connection db, Path data) throws IOException, SQLException {
        if (!db.getAutoCommit()) {
            throw new IllegalArgumentException("迁移工具需要独占一个自动提交连接");
        }
        db.setAutoCommit(false);
        try {
            var knowledge = new InMemoryKnowledgeRepository();
            for (var point : new KnowledgePointJsonReader().read(data.resolve("knowledge-points.json"))) {
                knowledge.insert(point);
                insert(db, "INSERT INTO knowledge_point VALUES (?, ?, ?, ?, ?)",
                        point.getId(), point.getName(), point.getSubject(), point.getChapter(), point.getGlobalWeight());
            }
            var questions = new QuestionJsonReader().read(data.resolve("question.json"));
            new QuestionBankValidator().validate(questions, knowledge);
            for (var q : questions) {
                insert(db, "INSERT INTO bank_question VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        q.getId(), q.getKnowledgePointId(), q.getType().name(), q.getStem(), q.getAnswer(),
                        q.getExplanation(), q.getDirectKnowledge(), q.getActive(),
                        q.getDefaultScore(), json.writeValueAsString(q.getOptions()));
            }

            Path accounts = data.resolve("accounts");
            var accountOwners = new HashSet<String>();
            if (Files.isDirectory(accounts)) {
                try (var entries = Files.list(accounts)) {
                    for (Path file : entries.filter(p -> p.getFileName().toString().endsWith(".account")).toList()) {
                        String name = file.getFileName().toString();
                        String owner = name.substring(0, name.length() - ".account".length());
                        if (!LocalAccountService.normalizeUsername(owner).equals(owner)) {
                            throw new IOException("账户文件名未规范化");
                        }
                        String credential = Files.readString(file);
                        if (!credential.matches("[a-f0-9]{32}:[a-f0-9]{64}")) {
                            throw new IOException("账户摘要格式无效");
                        }
                        insert(db, "INSERT INTO account VALUES (?, ?)", owner, credential);
                        accountOwners.add(owner);
                        importWorkspace(db, owner, data.resolve("users").resolve(owner));
                    }
                }
            }
            Path users = data.resolve("users");
            if (Files.isDirectory(users)) {
                try (var entries = Files.list(users)) {
                    for (Path directory : entries.filter(Files::isDirectory).toList()) {
                        if (!accountOwners.contains(directory.getFileName().toString())) {
                            throw new IOException("用户工作区缺少对应账户：" + directory.getFileName());
                        }
                    }
                }
            }
            // 旧版根目录下的试卷没有账户归属，迁入独立的只读命名空间。
            insert(db, "INSERT INTO account VALUES (?, NULL)", LEGACY_OWNER);
            importWorkspace(db, LEGACY_OWNER, data);
            db.commit();
        } catch (IOException | SQLException | RuntimeException failure) {
            try {
                db.rollback();
            } catch (SQLException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
        // 此连接由调用者关闭。保持手动提交状态，避免失败路径上恢复自动提交导致隐式提交。
    }

    private void importWorkspace(Connection db, String owner, Path directory) throws IOException, SQLException {
        Path settingsFile = directory.resolve("practice-settings.json");
        if (Files.exists(settingsFile)) {
            var settings = json.readValue(settingsFile.toFile(), PracticeSettings.class);
            insert(db, "INSERT INTO practice_settings VALUES (?, ?, ?, ?, ?, ?, ?)",
                    owner, settings.choice(), settings.fillBlank(), settings.subjective(),
                    settings.reviewPercent(), json.writeValueAsString(settings.subjects()), settings.rotate());
        }
        Path paperFile = directory.resolve("papers.json");
        List<Paper> papers = Files.exists(paperFile)
                ? json.readValue(paperFile.toFile(), new TypeReference<List<Paper>>() {})
                : List.of();
        var results = new JsonGradingResultRepository(directory.resolve("results"));
        var remaining = new HashSet<>(results.findSavedPaperIds());
        for (var paper : papers) {
            insert(db, "INSERT INTO paper VALUES (?, ?)", owner, paper.paperId());
            for (var q : paper.questions()) {
                insert(db, "INSERT INTO paper_question VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        owner, paper.paperId(), q.questionNumber(), q.questionId(), q.knowledgePointId(),
                        q.type().name(), q.stem(), q.answer(), q.explanation(),
                        json.writeValueAsString(q.options()), q.score());
            }
            if (remaining.remove(paper.paperId())) {
                insertResult(db, owner, paper, results.findByPaperId(paper.paperId()).orElseThrow());
            }
        }
        if (!remaining.isEmpty()) {
            throw new IOException("成绩缺少对应试卷：" + remaining);
        }
    }

    private void insertResult(Connection db, String owner, Paper paper, GradingResult result) throws SQLException {
        new StatisticsService().summarizeByKnowledgePoint(paper, result);
        if (!result.scoresByQuestionNumber().isEmpty()
                && result.scoresByQuestionNumber().size() != paper.questions().size()) {
            throw new IllegalArgumentException("成绩包含多余的题号");
        }
        insert(db, "INSERT INTO grading_result VALUES (?, ?, ?, ?, ?, ?, ?)",
                owner, result.paperId(), result.objectiveEarned(), result.objectiveMax(),
                result.subjectiveEarned(), result.subjectiveMax(), result.submittedAt());
        for (var entry : result.scoresByQuestionNumber().entrySet()) {
            insert(db, "INSERT INTO grading_score VALUES (?, ?, ?, ?)",
                    owner, result.paperId(), entry.getKey(), entry.getValue());
        }
    }

    private static void insert(Connection db, String sql, Object... values) throws SQLException {
        // SQL 模板由程序定义，JSON 中的值只作为参数绑定。
        try (var statement = db.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            statement.executeUpdate();
        }
    }
}
