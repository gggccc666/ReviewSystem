
package reviewsystem.service;

import org.springframework.stereotype.Component;
import reviewsystem.domain.model.strategy.WeightedSelectionStrategy;
import reviewsystem.infrastructure.mybatis.MyBatisPaperRepository;
import reviewsystem.infrastructure.mybatis.MyBatisWorkspaceStore;
import reviewsystem.infrastructure.mybatis.ReviewMapper;
import reviewsystem.repository.KnowledgeRepository;

@Component
public final class AccountPaperServices {
    private final ReviewMapper mapper;
    private final MyBatisWorkspaceStore workspace;
    private final QuestionService questions;
    private final KnowledgeRepository knowledge;
    private final QuestionWeightCalculator weights;
    private final WeightedSelectionStrategy selection;

    public AccountPaperServices(ReviewMapper mapper, MyBatisWorkspaceStore workspace, QuestionService questions,
                                KnowledgeRepository knowledge, QuestionWeightCalculator weights,
                                WeightedSelectionStrategy selection) {
        this.mapper = mapper;
        this.workspace = workspace;
        this.questions = questions;
        this.knowledge = knowledge;
        this.weights = weights;
        this.selection = selection;
    }

    public PaperService forOwner(String owner) {
        // owner 是本次调用的值，不能写进共享 Bean 的字段。
        return new PaperService(questions, knowledge, weights, selection,
                () -> Math.toIntExact(workspace.nextPaperId(owner)), new MyBatisPaperRepository(mapper, owner));
    }
}
