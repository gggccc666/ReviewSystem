package reviewsystem.infrastructure.mybatis;

import org.apache.ibatis.annotations.Param;
import reviewsystem.domain.model.GradingResult;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.domain.model.QuestionType;

import java.util.List;

public interface ReviewMapper {
    KnowledgePoint knowledgeById(int id);
    List<KnowledgePoint> knowledgeBySubject(String subject);
    int insertKnowledge(KnowledgePoint point);
    int updateKnowledge(KnowledgePoint point);
    Integer lockQuestion(int id);
    QuestionRow questionById(int id);
    List<QuestionRow> questions();
    int insertQuestion(QuestionRow question);
    int updateQuestion(QuestionRow question);
    String accountCredential(@Param("owner") String owner);
    int insertAccount(@Param("owner") String owner, @Param("credential") String credential);
    String lockAccount(@Param("owner") String owner);
    int maxPaperId(@Param("owner") String owner);
    Integer paperId(@Param("owner") String owner, @Param("id") int id);
    Integer lockPaper(@Param("owner") String owner, @Param("id") int id);
    int insertPaper(@Param("owner") String owner, @Param("id") int id);
    List<SnapshotRow> snapshots(@Param("owner") String owner, @Param("id") int id);
    int insertSnapshot(@Param("owner") String owner, @Param("id") int id, @Param("q") SnapshotRow question);
    ResultRow result(@Param("owner") String owner, @Param("id") int id);
    List<Integer> gradedIds(@Param("owner") String owner);
    List<ScoreRow> scores(@Param("owner") String owner, @Param("id") int id);
    int insertResult(@Param("owner") String owner, @Param("r") GradingResult result);
    int insertScore(@Param("owner") String owner, @Param("id") int id, @Param("number") int number, @Param("earned") double earned);
    SettingsRow settings(@Param("owner") String owner);
    int saveSettings(@Param("owner") String owner, @Param("s") SettingsRow settings);

    // 与 SQL 投影逐列对应。JSON 字段先保留为字符串，由仓库适配器转换。
    record QuestionRow(int id, int knowledgeId, QuestionType type, String stem, String answer,
                       String explanation, boolean directKnowledge, boolean active, double score, String options) {}
    record SnapshotRow(int number, int questionId, int knowledgeId, QuestionType type, String stem,
                       String answer, String explanation, String options, double score) {}
    record ResultRow(int paperId, double objectiveEarned, double objectiveMax, double subjectiveEarned,
                     double subjectiveMax, String submittedAt) {}
    record ScoreRow(int number, double earned) {}
    record SettingsRow(int choice, int fillBlank, int subjective, int reviewPercent, String subjects, boolean rotate) {}
}
