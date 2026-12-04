package reviewsystem.repository;
import java.util.*;
import reviewsystem.domain.model.KnowledgePoint;

/**
 * 使用 HashMap 实现知识点仓储。
 * 每个仓储实例拥有独立数据，程序退出后数据随之丢失。
 * 当前实现用于单线程 CLI 和测试。
 */
public class InMemoryKnowledgeRepository implements KnowledgeRepository{
    // 键为知识点编号，值为不可变的知识点对象。
    // final 固定 Map 引用，Map 中的记录仍然可以新增和替换。
    private final Map<Integer,KnowledgePoint> pointsById=new HashMap<>();
    @Override
    /** {@inheritDoc} */
    public Optional<KnowledgePoint> findById(int id){
            // Map 查询不到时返回 null，ofNullable 将其转换成空 Optional。
            return Optional.ofNullable(pointsById.get(id));

    }
    @Override
    /** {@inheritDoc} */
    public List<KnowledgePoint> findBySubject(String subject) {
        Collection<KnowledgePoint> points=pointsById.values();
        // 新建结果列表，调用方修改列表时不会改变仓储中的记录。
        List<KnowledgePoint> foundPoints=new ArrayList<>();
        for(KnowledgePoint kp:points){
            if(kp.getSubject().equals(subject)){
                foundPoints.add(kp);
            }
        }
        return foundPoints;
    }
    @Override
    /** {@inheritDoc} */
    public void insert(KnowledgePoint knowledgePoint){
        int id=knowledgePoint.getId();
        if(pointsById.containsKey(id)){
            throw new IllegalArgumentException("知识点已存在，请勿重复加入。");
        }
        // 检查存在性之后再写入，put 会保存或替换该编号对应的对象。
        pointsById.put(id,knowledgePoint);
    }
    @Override
    /** {@inheritDoc} */
    public void update(KnowledgePoint knowledgePoint){
        int id=knowledgePoint.getId();
        if(!pointsById.containsKey(id)){
            throw new IllegalArgumentException("待更新的知识点不存在，请先调用insert插入知识点。");
        }
        // 检查存在性之后再写入，put 会保存或替换该编号对应的对象。
        pointsById.put(id,knowledgePoint);
    }
}