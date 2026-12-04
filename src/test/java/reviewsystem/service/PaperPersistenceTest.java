package reviewsystem.service;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperGenerationPreview;
import reviewsystem.domain.model.PaperQuestion;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.InMemoryPaperRepository;
import reviewsystem.repository.InMemoryQuestionRepository;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperPersistenceTest {

    private final InMemoryQuestionRepository questionRepository =
            new InMemoryQuestionRepository();
    private final InMemoryKnowledgeRepository knowledgeRepository =
            new InMemoryKnowledgeRepository();
    private final CountingPaperRepository paperRepository =
            new CountingPaperRepository();
    private final AtomicInteger idCalls = new AtomicInteger();

    private final PaperService paperService = new PaperService(
            new DefaultQuestionService(questionRepository),
            knowledgeRepository,
            new QuestionWeightCalculator(),
            (candidates, weights, count) -> List.of(102, 101),
            () -> 1000 + idCalls.incrementAndGet(),
            paperRepository
    );

    @Test
    void previewDoesNotSaveAndConfirmationCanBeReadBackById() {
        knowledgeRepository.insert(new KnowledgePoint(
                7, "二进制", "计算机组成原理", "数据表示", 0.8
        ));
        questionRepository.insert(choiceQuestion(101, "B"));
        questionRepository.insert(choiceQuestion(102, "A"));

        PaperGenerationPreview preview =
                paperService.preview(QuestionType.CHOICE, 2, Map.of());

        assertEquals(0, idCalls.get());
        assertEquals(0, paperRepository.insertCalls);

        Paper confirmed = paperService.confirmGeneration(preview);

        assertEquals(1001, confirmed.paperId());
        assertEquals(1, idCalls.get());
        assertEquals(1, paperRepository.insertCalls);

        questionRepository.update(choiceQuestion(102, "B"));

        Paper saved = paperService.getById(1001).orElseThrow();
        assertEquals(confirmed, saved);
        assertEquals(List.of(102, 101),
                saved.questions().stream().map(PaperQuestion::questionId).toList());
        assertEquals("A", saved.questions().get(0).answer());
        assertTrue(paperService.getById(9999).isEmpty());
    }

    @Test
    void missingQuestionDoesNotAllocateIdOrSavePaper() {
        questionRepository.insert(choiceQuestion(101, "A"));

        assertConfirmationHasNoSideEffects(choicePreview(101, 102));
    }

    @Test
    void duplicateQuestionDoesNotAllocateIdOrSavePaper() {
        questionRepository.insert(choiceQuestion(102, "A"));

        IllegalArgumentException exception =
                assertConfirmationHasNoSideEffects(choicePreview(102, 102));

        assertTrue(exception.getMessage().contains("重复"));
        assertTrue(exception.getMessage().contains("102"));
    }

    @Test
    void repositoryRejectsDuplicatePaperIdAndKeepsOriginalPaper() {
        InMemoryPaperRepository repository = new InMemoryPaperRepository();
        Paper original = new Paper(1001, List.of());
        Paper duplicate = new Paper(1001, List.of());

        repository.insert(original);

        assertThrows(IllegalArgumentException.class, () -> repository.insert(duplicate));
        assertSame(original, repository.findById(1001).orElseThrow());
    }

    private IllegalArgumentException assertConfirmationHasNoSideEffects(
            PaperGenerationPreview preview
    ) {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> paperService.confirmGeneration(preview)
        );

        assertEquals(0, idCalls.get());
        assertEquals(0, paperRepository.insertCalls);
        return exception;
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

    private static final class CountingPaperRepository extends InMemoryPaperRepository {
        private int insertCalls;

        @Override
        public void insert(Paper paper) {
            insertCalls++;
            super.insert(paper);
        }
    }
}