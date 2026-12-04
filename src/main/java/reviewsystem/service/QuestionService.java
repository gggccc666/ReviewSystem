package reviewsystem.service;

import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.QuestionRepository;

import java.util.*;


public interface QuestionService {
    Optional<Question> getById(int questionId);
    /*List<Question> findQuestions(QuestionQuery query);*/
    List<Question> findActiveByType(QuestionType type);
    void addQuestion(Question question);
    void updateQuestion(Question question);
    void deleteQuestion(int questionId);
}
