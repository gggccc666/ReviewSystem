package reviewsystem.domain.model.strategy;

import reviewsystem.domain.model.Question;

import java.util.*;

public interface WeightedSelectionStrategy {
    List<Integer> select(List<Question> candidates, Map<Integer,Double> weightById, int count);
}
