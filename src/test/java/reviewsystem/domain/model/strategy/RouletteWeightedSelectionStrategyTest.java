package reviewsystem.domain.model.strategy;

import org.junit.jupiter.api.Test;
import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouletteWeightedSelectionStrategyTest {

    @Test
    void selectsAllCandidatesWithoutRepeatingOrChangingInput() {
        Question first = question(101);
        Question second = question(102);
        Question third = question(103);
        List<Question> original = List.of(first, second, third);
        List<Question> candidates = new ArrayList<>(original);
        WeightedSelectionStrategy strategy =
                new RouletteWeightedSelectionStrategy(new Random(42));

        List<Integer> selected = strategy.select(
                candidates, Map.of(101, 1.0, 102, 2.0, 103, 7.0), 3);

        assertEquals(3, selected.size());
        assertEquals(Set.of(101, 102, 103), new HashSet<>(selected));
        assertEquals(original, candidates);
    }

    @Test
    void selectsSecondCandidateAtIntervalBoundary() {
        Random fixedPosition = new Random() {
            @Override
            public double nextDouble(double bound) {
                assertEquals(4.0, bound);
                return 1.0;
            }
        };
        WeightedSelectionStrategy strategy =
                new RouletteWeightedSelectionStrategy(fixedPosition);

        List<Integer> selected = strategy.select(
                List.of(question(101), question(102)),
                Map.of(101, 1.0, 102, 3.0),
                1);

        assertEquals(List.of(102), selected);
    }

    @Test
    void rejectsMissingWeightAndReportsQuestionId() {
        WeightedSelectionStrategy strategy =
                new RouletteWeightedSelectionStrategy(new Random(42));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> strategy.select(
                        List.of(question(101), question(102)),
                        Map.of(101, 1.0),
                        1));

        assertTrue(exception.getMessage().contains("102"));
    }

    private static Question question(int id) {
        return Question.createWithoutChoice(
                id, 4, QuestionType.FILL_BLANK,
                "练习题 " + id + "：三元组表记录矩阵的____元素。",
                "非零", "零元素可以省略。",
                true, true, 2.0);
    }
}