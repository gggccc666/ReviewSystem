package reviewsystem.service;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.KnowledgeRepository;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestionWeightCalculatorTest {

    private final QuestionWeightCalculator calculator = new QuestionWeightCalculator();

    @Test
    void calculatesWeightForEachQuestionSharingAKnowledgePoint() {
        KnowledgeRepository repository = repositoryWithWeight(0.6);

        Map<Integer, Double> weights = calculator.calculate(
                List.of(question(101), question(102)),
                repository,
                Map.of(4, 8.0));

        assertEquals(Set.of(101, 102), weights.keySet());
        assertEquals(0.7, weights.get(101), 1e-9);
        assertEquals(0.7, weights.get(102), 1e-9);
    }

    @Test
    void usesDefaultWeaknessWhenNoRecordExists() {
        KnowledgeRepository repository = repositoryWithWeight(0.6);

        Map<Integer, Double> weights = calculator.calculate(
                List.of(question(101)), repository, Map.of());

        assertEquals(0.55, weights.get(101), 1e-9);
    }

    @Test
    void givesZeroCombinedWeightTheMinimumPositiveWeight() {
        KnowledgeRepository repository = repositoryWithWeight(0.0);

        Map<Integer, Double> weights = calculator.calculate(
                List.of(question(101)), repository, Map.of(4, 0.0));

        assertEquals(0.01, weights.get(101), 1e-9);
    }

    private static KnowledgeRepository repositoryWithWeight(double globalWeight) {
        KnowledgeRepository repository = new InMemoryKnowledgeRepository();
        repository.insert(new KnowledgePoint(
                4, "稀疏矩阵", "数据结构", "数组", globalWeight));
        return repository;
    }

    private static Question question(int id) {
        return Question.createWithoutChoice(
                id, 4, QuestionType.FILL_BLANK,
                "三元组表记录稀疏矩阵的____元素。",
                "非零", "零元素可以省略。",
                true, true, 2.0);
    }
}