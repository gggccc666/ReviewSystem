package reviewsystem.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.service.DefaultKnowledgeService;

class ReviewApplicationTest {

    @Test
    void applicationStartsWithoutException() {
        KnowledgePoint point2=new KnowledgePoint(2,"银行家算法","操作系统","进程",0.8);
        InMemoryKnowledgeRepository runningRepository=new InMemoryKnowledgeRepository();
        DefaultKnowledgeService runningService=new DefaultKnowledgeService(runningRepository);
        runningService.addKnowledgePoint(point2);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);

        ReviewApplication.run(new Scanner("操作系统\n"), out, runningService);

        assertTrue(buffer.toString(StandardCharsets.UTF_8).contains("银行家算法"));
    }
}