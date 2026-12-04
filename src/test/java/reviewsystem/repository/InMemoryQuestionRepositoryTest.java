package reviewsystem.repository;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InMemoryQuestionRepositoryTest {

    @Test
    void rejectsDuplicateIdAndKeepsOriginalQuestion() {
        QuestionRepository repository = new InMemoryQuestionRepository();

        Question original = Question.createWithoutChoice(
                1, 4, QuestionType.FILL_BLANK,
                "三元组表记录稀疏矩阵的____元素。",
                "非零", "零元素可以省略。",
                true, true, 2.0);

        Question duplicate = Question.createWithoutChoice(
                1, 4, QuestionType.FILL_BLANK,
                "三元组记录行号、列号和元素的____。",
                "值", "三元组保存元素的位置和值。",
                true, true, 2.0);

        repository.insert(original);

        assertThrows(IllegalArgumentException.class,
                () -> repository.insert(duplicate));

        assertSame(original, repository.findById(1).orElseThrow());
        assertEquals(1, repository.findAll().size());
    }
}