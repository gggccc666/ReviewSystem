package reviewsystem.repository;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import reviewsystem.domain.model.*;

public class InMemoryKnowledgeRepositoryTest {
    @Test
    void rejectsDuplicateIdAndKeepsOriginalPoint() {
        KnowledgeRepository repository = new InMemoryKnowledgeRepository();
        KnowledgePoint original =
                new KnowledgePoint(1, "深度优先搜索", "数据结构", "图", 0.7);
        KnowledgePoint duplicate =
                new KnowledgePoint(1, "广度优先搜索", "数据结构", "图", 0.6);

        repository.insert(original);

        assertThrows(IllegalArgumentException.class, () -> repository.insert(duplicate));
        assertEquals("深度优先搜索", repository.findById(1).orElseThrow().getName());
    }

}
