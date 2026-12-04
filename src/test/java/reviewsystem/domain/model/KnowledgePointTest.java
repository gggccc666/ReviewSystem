package reviewsystem.domain.model;
import org.junit.jupiter.api.Test;
import reviewsystem.infrastructure.json.KnowledgePointJsonReader;

import java.nio.file.Path;
import java.util.*;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KnowledgePointTest {

    @Test
    void acceptsBoundaryWeights() {
        KnowledgePoint min =
                new KnowledgePoint(1, "深度优先搜索", "数据结构", "图", 0.0);
        KnowledgePoint max =
                new KnowledgePoint(2, "广度优先搜索", "数据结构", "图", 1.0);

        assertEquals(0.0, min.getGlobalWeight());
        assertEquals(1.0, max.getGlobalWeight());
    }

    @Test
    void rejectsNaNWeight() {
        assertThrows(IllegalArgumentException.class, () ->
                new KnowledgePoint(1, "深度优先搜索", "数据结构", "图", Double.NaN));
    }

    @Test
    void readAllKnowledgePoints ()throws IOException{
        Path path= Path.of("data","knowledge-points.json");
        KnowledgePointJsonReader reader=new KnowledgePointJsonReader();
        List<KnowledgePoint> knowledgePoints=reader.read(path);
        assertEquals(7,knowledgePoints.size());
        assertEquals("数组",knowledgePoints.get(0).getChapter());
    }
}