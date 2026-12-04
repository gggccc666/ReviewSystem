package reviewsystem.service;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperGenerationPreview;
import reviewsystem.domain.model.PaperQuestion;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.InMemoryPaperRepository;
import reviewsystem.repository.InMemoryQuestionRepository;
import reviewsystem.repository.PaperRepository;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperServiceTest {

    private final InMemoryQuestionRepository questionRepository =
            new InMemoryQuestionRepository();

    private final PaperService paperService = new PaperService(
            new DefaultQuestionService(questionRepository),
            new InMemoryKnowledgeRepository(),
            new QuestionWeightCalculator(),
            (candidates, weights, count) -> {
                throw new AssertionError("确认试卷时不应重新抽题");
            }, () -> 1011,
            new InMemoryPaperRepository()
    );

    @Test
    void confirmsQuestionsInPreviewOrderAndKeepsTheOriginalAnswer() {
        questionRepository.insert(choiceQuestion(101, "B"));
        questionRepository.insert(choiceQuestion(102, "A"));

        Paper paper = paperService.confirmGeneration(choicePreview(102, 101));

        assertEquals(List.of(102, 101),
                paper.questions().stream().map(PaperQuestion::questionId).toList());
        assertEquals(List.of(1, 2),
                paper.questions().stream().map(PaperQuestion::questionNumber).toList());

        PaperQuestion firstQuestion = paper.questions().get(0);
        assertEquals(2.0, firstQuestion.score());
        assertEquals("A", firstQuestion.answer());

        questionRepository.update(choiceQuestion(102, "B"));

        assertEquals("B", questionRepository.findById(102).orElseThrow().getAnswer());
        assertEquals("A", firstQuestion.answer());
    }

    @Test
    void rejectsPreviewWhenAQuestionIsMissing() {
        questionRepository.insert(choiceQuestion(101, "A"));

        assertRequiresNewPreview(choicePreview(101, 102), 102);
    }

    @Test
    void rejectsPreviewWhenAQuestionIsInactive() {
        questionRepository.insert(choiceQuestion(102, "A").withActive(false));

        assertRequiresNewPreview(choicePreview(102), 102);
    }

    @Test
    void rejectsPreviewWhenAQuestionTypeHasChanged() {
        questionRepository.insert(Question.createWithoutChoice(
                102, 7, QuestionType.FILL_BLANK,
                "二进制的基数是 ____", "2", "二进制使用两个数字",
                true, true, 2.0
        ));

        assertRequiresNewPreview(choicePreview(102), 102);
    }

    private void assertRequiresNewPreview(PaperGenerationPreview preview, int questionId) {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paperService.confirmGeneration(preview)
        );

        assertTrue(exception.getMessage().contains(String.valueOf(questionId)));
        assertTrue(exception.getMessage().contains("重新预览"));
    }

    private static PaperGenerationPreview choicePreview(Integer... questionIds) {
        return new PaperGenerationPreview(
                QuestionType.CHOICE, questionIds.length, List.of(questionIds)
        );
    }

    private static Question choiceQuestion(int id, String answer) {
        return Question.createChoice(
                id, 7, "请选择正确答案", answer, "答案解析",
                true, true, 2.0, Map.of("A", "选项 A", "B", "选项 B")
        );
    }
}