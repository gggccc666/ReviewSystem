
package reviewsystem.infrastructure.mybatis;

import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.QuestionRepository;

import java.util.List;
import java.util.Optional;

public final class MyBatisQuestionRepository implements QuestionRepository {
    private final ReviewMapper mapper;

    public MyBatisQuestionRepository(ReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<Question> findById(int id) {
        return Optional.ofNullable(mapper.questionById(id)).map(MyBatisQuestionRepository::toDomain);
    }

    @Override
    public List<Question> findAll() {
        return mapper.questions().stream().map(MyBatisQuestionRepository::toDomain).toList();
    }

    @Override
    public void insert(Question question) {
        mapper.insertQuestion(toRow(question));
    }

    @Override
    public void update(Question question) {
        if (mapper.updateQuestion(toRow(question)) == 0 && findById(question.getId()).isEmpty()) {
            throw new IllegalArgumentException("题目不存在");
        }
    }

    private static Question toDomain(ReviewMapper.QuestionRow q) {
        if (q.type() == QuestionType.CHOICE) {
            return Question.createChoice(q.id(), q.knowledgeId(), q.stem(), q.answer(), q.explanation(),
                    q.directKnowledge(), q.active(), q.score(), JsonColumns.options(q.options()));
        }
        return Question.createWithoutChoice(q.id(), q.knowledgeId(), q.type(), q.stem(), q.answer(),
                q.explanation(), q.directKnowledge(), q.active(), q.score());
    }

    private static ReviewMapper.QuestionRow toRow(Question q) {
        return new ReviewMapper.QuestionRow(q.getId(), q.getKnowledgePointId(), q.getType(), q.getStem(),
                q.getAnswer(), q.getExplanation(), q.getDirectKnowledge(), q.getActive(),
                q.getDefaultScore(), JsonColumns.write(q.getOptions()));
    }
}
