package reviewsystem.service;

import reviewsystem.domain.model.GradingResult;
import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperQuestion;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

public final class StatisticsService {

    public Map<Integer, KnowledgeScore> summarizeByKnowledgePoint(
            Paper paper, GradingResult result
    ) {
        if (paper.paperId() != result.paperId()) {
            throw new IllegalArgumentException("试卷与成绩的 ID 不一致");
        }

        Map<Integer, Double> questionScores = result.scoresByQuestionNumber();
        if (questionScores.isEmpty()) {
            // 旧版成绩只保存总分，没有逐题明细可供汇总。
            return Map.of();
        }

        Map<Integer, KnowledgeScore> totals = new TreeMap<>();
        for (PaperQuestion question : paper.questions()) {
            // 卷内题号对应本次得分，知识点 ID 和满分来自试卷快照。
            Double earned = questionScores.get(question.questionNumber());
            if (earned == null || !Double.isFinite(earned)
                    || earned < 0.0 || earned > question.score()) {
                throw new IllegalArgumentException(
                        "第 " + question.questionNumber() + " 题的得分明细无效"
                );
            }

            totals.merge(
                    question.knowledgePointId(),
                    new KnowledgeScore(earned, question.score()),
                    KnowledgeScore::plus
            );
        }

        return Collections.unmodifiableMap(totals);
    }

    public void updateWeakness(Map<Integer, Double> weakness, Paper paper, GradingResult result) {
        summarizeByKnowledgePoint(paper, result).forEach((id, score) -> {
            double previous = weakness.getOrDefault(id, 5.0);
            // 得分率越低，目标薄弱值越高。保留四分之三的历史，避免一次作答改变太大。
            double target = 10.0 * (1.0 - score.rate());
            weakness.put(id, previous * 0.75 + target * 0.25);
        });
    }

    public void updateMistakes(java.util.Set<Integer> mistakes, Paper paper, GradingResult result) {
        // 按卷号回放时，最近一份有逐题明细的试卷决定该题是否仍是错题。
        for (PaperQuestion question : paper.questions()) {
            Double earned = result.scoresByQuestionNumber().get(question.questionNumber());
            if (earned != null && earned < question.score()) {
                mistakes.add(question.questionId());
            } else if (earned != null) {
                mistakes.remove(question.questionId());
            }
        }
    }

    public record KnowledgeScore(double earned, double max) {
        private KnowledgeScore plus(KnowledgeScore other) {
            return new KnowledgeScore(earned + other.earned, max + other.max);
        }

        public double rate() {
            return earned / max;
        }
    }
}