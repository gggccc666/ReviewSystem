package reviewsystem.service;

import java.util.Optional;
import reviewsystem.domain.model.*;
import java.util.List;

/**
 * 定义 CLI 等调用方可以使用的知识点业务操作。
 * 调用方通过此接口使用服务，具体实现由创建对象时决定。
 */
public interface KnowledgeService{
    /**
     * 查询指定知识点。
     * @param knowledgePointId 知识点编号
     * @return 找到的知识点，未找到时返回 Optional.empty()
     */
    Optional<KnowledgePoint> getById(int knowledgePointId);
    /**
     * 查询指定科目的知识点。
     * @param subject 科目名称，按完整字符串匹配
     * @return 查询结果，没有匹配项时返回空列表
     */
    List<KnowledgePoint> findBySubject(String subject);
    /**
     * 新增知识点。
     * @param knowledgepoint 待新增的知识点
     * @throws IllegalArgumentException 编号已经存在时抛出
     */
    void addKnowledgePoint(KnowledgePoint knowledgepoint);
    /**
     * 更新已有知识点。
     * @param knowledgepoint 包含原编号和更新后字段的知识点
     * @throws IllegalArgumentException 编号不存在时抛出
     */
    void updateKnowledgePoint(KnowledgePoint knowledgepoint);
}