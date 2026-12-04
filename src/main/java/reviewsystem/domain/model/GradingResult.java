package reviewsystem.domain.model;

import java.util.Map;

public record GradingResult(
        int paperId,
        double objectiveEarned,
        double objectiveMax,
        double subjectiveEarned,
        double subjectiveMax,
        Map<Integer, Double> scoresByQuestionNumber,
        String submittedAt
) {
    public GradingResult {
        // 旧版成绩 JSON 没有逐题明细，用空 Map 表示历史明细缺失。
        scoresByQuestionNumber = scoresByQuestionNumber == null
                ? Map.of()
                : Map.copyOf(scoresByQuestionNumber);
    }

    public GradingResult(int paperId, double objectiveEarned, double objectiveMax,
                         double subjectiveEarned, double subjectiveMax,
                         Map<Integer, Double> scoresByQuestionNumber) {
        // 使用 ISO 8601 字符串保存提交时间。旧成绩缺少该字段时仍可读。
        this(paperId, objectiveEarned, objectiveMax, subjectiveEarned, subjectiveMax,
                scoresByQuestionNumber, java.time.Instant.now().toString());
    }

    public double totalEarned() {
        return objectiveEarned + subjectiveEarned;
    }

    public double totalMax() {
        return objectiveMax + subjectiveMax;
    }
}