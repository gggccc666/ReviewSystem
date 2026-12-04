package reviewsystem.domain.model;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperQuestionTest {

    @Test
    void keepsQuestionNumberAndOriginalQuestionId() {
        PaperQuestion snapshot = new PaperQuestion(
                1, 102, 7, QuestionType.CHOICE,
                "请选择正确答案", Map.of("A", "选项 A", "B", "选项 B"),
                "A", "A 是正确答案", 2.0
        );

        assertEquals(1, snapshot.questionNumber());
        assertEquals(102, snapshot.questionId());
    }

    @Test
    void keepsAnUnmodifiableCopyOfOptions() {
        Map<String, String> sourceOptions = new HashMap<>(
                Map.of("A", "原选项", "B", "选项 B")
        );
        PaperQuestion snapshot = new PaperQuestion(
                1, 102, 7, QuestionType.CHOICE,
                "请选择正确答案", sourceOptions,
                "A", "A 是正确答案", 2.0
        );

        sourceOptions.put("A", "新选项");

        assertEquals("原选项", snapshot.options().get("A"));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.options().put("A", "再次修改"));
    }

    @Test
    void acceptsEmptyOptionsForFillBlankQuestion() {
        PaperQuestion snapshot = new PaperQuestion(
                1, 101, 7, QuestionType.FILL_BLANK,
                "二进制的基数是 ____", Map.of(),
                "2", "二进制使用 0 和 1 两个数字", 1.0
        );

        assertTrue(snapshot.options().isEmpty());
    }
}