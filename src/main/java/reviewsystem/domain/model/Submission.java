package reviewsystem.domain.model;

import java.util.Map;

public record Submission(int paperId, Map<Integer, String> answersByQuestionNumber) {

    public Submission {
        answersByQuestionNumber = Map.copyOf(answersByQuestionNumber);
    }
}