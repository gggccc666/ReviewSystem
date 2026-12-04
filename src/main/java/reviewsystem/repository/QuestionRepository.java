package reviewsystem.repository;

import reviewsystem.domain.model.Question;

import java.util.*;

public interface QuestionRepository {
    Optional<Question> findById(int id);
    List<Question> findAll();
    void insert(Question question);
    void update(Question question);
}
