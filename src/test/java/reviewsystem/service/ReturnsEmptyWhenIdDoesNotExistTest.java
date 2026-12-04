package reviewsystem.service;

import org.junit.jupiter.api.Test;

import reviewsystem.repository.InMemoryKnowledgeRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ReturnsEmptyWhenIdDoesNotExistTest{
    @Test
    void returnsEmptyTest(){
        InMemoryKnowledgeRepository repository=new InMemoryKnowledgeRepository();
        DefaultKnowledgeService service=new DefaultKnowledgeService(repository);
        assertEquals(Optional.empty(),service.getById(100));
    }
}
