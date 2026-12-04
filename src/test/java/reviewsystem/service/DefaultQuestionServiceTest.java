package reviewsystem.service;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.InMemoryQuestionRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultQuestionServiceTest {

    @Test
    void deactivatedQuestionRemainsAccessibleByIdButIsExcludedFromCandidates() {
        QuestionService service =
                new DefaultQuestionService(new InMemoryQuestionRepository());

        Question question = Question.createWithoutChoice(
                1, 4, QuestionType.FILL_BLANK,
                "三元组表记录稀疏矩阵的____元素。",
                "非零", "零元素可以省略。",
                true, true, 2.0);

        int id = question.getId();
        service.addQuestion(question);

        assertEquals(1, service.findActiveByType(QuestionType.FILL_BLANK).size());

        service.deleteQuestion(id);

        Question deactivated = service.getById(id).orElseThrow();
        assertFalse(deactivated.getActive());
        assertTrue(service.findActiveByType(QuestionType.FILL_BLANK).isEmpty());
    }
}