package reviewsystem.service;

import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperQuestion;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.domain.model.Submission;

import java.util.LinkedHashMap;
import java.util.Map;

public final class GradingService {

    public ObjectiveScore gradeObjectiveQuestions(Paper paper, Submission submission) {
        double earnedScore = 0.0;
        double maxScore = 0.0;
        int pendingSubjectiveCount = 0;
        Map<Integer, Double> scoresByQuestionNumber = new LinkedHashMap<>();

        for (PaperQuestion question : paper.questions()) {
            if (question.type() == QuestionType.SUBJECTIVE_ITEM) {
                pendingSubjectiveCount++;
                continue;
            }

            // 用卷内题号从答题卡取答案，标准答案和满分都取自试卷快照。
            int questionNumber = question.questionNumber();
            String submittedAnswer = submission.answersByQuestionNumber()
                    .get(questionNumber).strip();
            String expectedAnswer = question.answer().strip();

            boolean correct = switch (question.type()) {
                case CHOICE -> expectedAnswer.equalsIgnoreCase(submittedAnswer);
                case FILL_BLANK -> expectedAnswer.equals(submittedAnswer);
                case SUBJECTIVE_ITEM -> throw new IllegalStateException("主观题需要自评");
            };

            // 答错或留空的题也记录 0 分，后续统计时仍计入该题满分。
            double questionScore = correct ? question.score() : 0.0;
            scoresByQuestionNumber.put(questionNumber, questionScore);
            earnedScore += questionScore;
            maxScore += question.score();
        }

        return new ObjectiveScore(
                earnedScore, maxScore, pendingSubjectiveCount, scoresByQuestionNumber
        );
    }

    public record ObjectiveScore(
            double earnedScore,
            double maxScore,
            int pendingSubjectiveCount,
            Map<Integer, Double> scoresByQuestionNumber
    ) {
        public ObjectiveScore {
            scoresByQuestionNumber = Map.copyOf(scoresByQuestionNumber);
        }
    }
}