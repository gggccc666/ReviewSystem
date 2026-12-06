
package reviewsystem.infrastructure.mybatis;

import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperQuestion;
import reviewsystem.repository.PaperRepository;

import java.util.Optional;

public final class MyBatisPaperRepository implements PaperRepository {
    private final ReviewMapper mapper;
    private final String owner;

    public MyBatisPaperRepository(ReviewMapper mapper, String owner) {
        this.mapper = mapper;
        this.owner = owner;
    }

    // 调用方必须在同一事务内保存卷头和全部快照。
    @Override
    public void insert(Paper paper) {
        mapper.insertPaper(owner, paper.paperId());
        for (var q : paper.questions()) {
            mapper.insertSnapshot(owner, paper.paperId(), new ReviewMapper.SnapshotRow(
                    q.questionNumber(), q.questionId(), q.knowledgePointId(), q.type(), q.stem(), q.answer(),
                    q.explanation(), JsonColumns.write(q.options()), q.score()));
        }
    }

    @Override
    public Optional<Paper> findById(int paperId) {
        if (mapper.paperId(owner, paperId) == null) {
            return Optional.empty();
        }
        var snapshots = mapper.snapshots(owner, paperId).stream()
                .map(q -> new PaperQuestion(q.number(), q.questionId(), q.knowledgeId(), q.type(), q.stem(),
                        JsonColumns.options(q.options()), q.answer(), q.explanation(), q.score()))
                .toList();
        return Optional.of(new Paper(paperId, snapshots));
    }
}
