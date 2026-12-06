
package reviewsystem.infrastructure.mybatis;

import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.repository.KnowledgeRepository;

import java.util.List;
import java.util.Optional;

public final class MyBatisKnowledgeRepository implements KnowledgeRepository {
    private final ReviewMapper mapper;

    public MyBatisKnowledgeRepository(ReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<KnowledgePoint> findById(int id) {
        return Optional.ofNullable(mapper.knowledgeById(id));
    }

    @Override
    public List<KnowledgePoint> findBySubject(String subject) {
        return mapper.knowledgeBySubject(subject);
    }

    @Override
    public void insert(KnowledgePoint point) {
        mapper.insertKnowledge(point);
    }

    @Override
    public void update(KnowledgePoint point) {
        if (mapper.updateKnowledge(point) == 0 && findById(point.getId()).isEmpty()) {
            throw new IllegalArgumentException("知识点不存在");
        }
    }
}
