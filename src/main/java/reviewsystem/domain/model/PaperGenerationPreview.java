package reviewsystem.domain.model;

import java.util.*;

public record PaperGenerationPreview(QuestionType type,
                                     int requestedCount,
                                     List<Integer> selectedQuestionIds) {
    public PaperGenerationPreview{
        selectedQuestionIds=List.copyOf(selectedQuestionIds);
    }
    public int actualCount(){
        return selectedQuestionIds().size();
    }
}
