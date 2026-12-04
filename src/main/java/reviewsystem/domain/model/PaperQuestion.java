package reviewsystem.domain.model;

import java.util.*;

public record PaperQuestion(int questionNumber,int questionId,int knowledgePointId,
                                QuestionType type,String stem,Map<String,String> options,
                                String answer,String explanation,double score) {
        public PaperQuestion{
            options=Map.copyOf(options);
        }

}
