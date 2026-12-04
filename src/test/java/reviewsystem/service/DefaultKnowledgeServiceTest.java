package reviewsystem.service;
import org.junit.jupiter.api.Test;

import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.KnowledgeRepository;

import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class DefaultKnowledgeServiceTest {
    @Test
    void findsExistingKnowledgePointById(){
        KnowledgeRepository repository=new InMemoryKnowledgeRepository();
        KnowledgePoint point=new KnowledgePoint(1,"深度优先搜索","数据结构","图",0.7);
        repository.insert(point);
        KnowledgeService service=new DefaultKnowledgeService(repository);
        Optional<KnowledgePoint> result=service.getById(1);
        assertEquals("深度优先搜索",result.orElseThrow().getName());
        KnowledgePoint newPoint=new KnowledgePoint(1,"广度优先搜索","数据结构","图",0.7);
        service.updateKnowledgePoint(newPoint);
        Optional<KnowledgePoint> newResult=service.getById(1);
        assertEquals("广度优先搜索", newResult.orElseThrow().getName());
    }
}
