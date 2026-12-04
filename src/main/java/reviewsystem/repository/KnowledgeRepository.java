package reviewsystem.repository;
import reviewsystem.domain.model.KnowledgePoint;
import java.util.List;
import java.util.Optional;

/**
 * 定义知识点的数据访问约定，供业务服务调用。
 * 实现类决定数据保存到内存、JSON 文件或数据库。
 */
public interface KnowledgeRepository{
    /**
     * 按编号查找知识点。
     * @param id 知识点编号
     * @return 找到的知识点，未找到时返回 Optional.empty()
     */
    Optional<KnowledgePoint> findById(int id);

    /**
     * 按完整科目名称精确匹配。
     * @param subject 科目名称
     * @return 匹配的知识点列表，没有匹配项时返回空列表
     */
    List<KnowledgePoint> findBySubject(String subject);

    /**
     * 新增知识点，保留已有记录。
     * @param knowledgePoint 待新增的知识点
     * @throws IllegalArgumentException 编号已经存在时抛出
     */
    void insert(KnowledgePoint knowledgePoint);

    /**
     * 按编号替换已有知识点。
     * @param knowledgePoint 包含原编号和更新后字段的知识点
     * @throws IllegalArgumentException 编号不存在时抛出
     */
    void update(KnowledgePoint knowledgePoint);
}