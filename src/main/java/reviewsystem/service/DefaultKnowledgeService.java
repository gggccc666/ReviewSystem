package reviewsystem.service;

import java.util.Optional;
import reviewsystem.domain.model.*;
import reviewsystem.repository.*;
import java.util.List;

/**
 * KnowledgeService 的具体实现，当前将知识点操作委托给仓储。
 * Default 是本项目选用的类名，表示当前采用的服务实现。
 * 后续增加业务规则时，可在调用仓储前组织校验和处理流程。
 */
public class DefaultKnowledgeService implements KnowledgeService{
    // 依赖仓储接口，构造时可以传入不同的数据访问实现。
    private final KnowledgeRepository runningRepo;
    /**
     * 通过构造器注入仓储，由调用方创建并传入同一个仓储实例。
     * @param repo 本服务使用的知识点仓储
     */
    public DefaultKnowledgeService(KnowledgeRepository repo){
        this.runningRepo=repo;
    }
    @Override
    /** {@inheritDoc} */
    public Optional<KnowledgePoint> getById(int knowledgePointId){
       return runningRepo.findById(knowledgePointId);
    }
    @Override
    /** {@inheritDoc} */
    public List<KnowledgePoint> findBySubject(String subject){
        return runningRepo.findBySubject(subject);
    }

    @Override
    /** {@inheritDoc} */
    public void addKnowledgePoint(KnowledgePoint knowledgePoint) {
        runningRepo.insert(knowledgePoint);
    }
    @Override
    /** {@inheritDoc} */
    public void updateKnowledgePoint(KnowledgePoint knowledgePoint){
        runningRepo.update(knowledgePoint);
    }
}
