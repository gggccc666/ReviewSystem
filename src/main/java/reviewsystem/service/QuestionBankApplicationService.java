
package reviewsystem.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reviewsystem.domain.model.Question;
import reviewsystem.infrastructure.mybatis.ReviewMapper;

import java.util.NoSuchElementException;

@Service
public class QuestionBankApplicationService {
    private final QuestionService questions;
    private final ReviewMapper mapper;

    public QuestionBankApplicationService(QuestionService questions, ReviewMapper mapper) {
        this.questions = questions;
        this.mapper = mapper;
    }

    @Transactional
    public Question update(Question replacement) {
        int id = replacement.getId();
        requireLockedQuestion(id);
        // 修改内容时保留锁内读到的状态，避免并发停用被较早的读取覆盖。
        boolean active = questions.getById(id).orElseThrow().getActive();
        Question updated = replacement.withActive(active);
        questions.updateQuestion(updated);
        return updated;
    }

    @Transactional
    public void deactivate(int id) {
        requireLockedQuestion(id);
        questions.deleteQuestion(id);
    }

    private void requireLockedQuestion(int id) {
        if (mapper.lockQuestion(id) == null) {
            throw new NoSuchElementException("题目不存在");
        }
    }
}
