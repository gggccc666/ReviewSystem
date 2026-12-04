package reviewsystem.domain.model.strategy;

import reviewsystem.domain.model.Question;

import java.util.*;

/**
 * 遍历candi，获得全部weight的List，同时获得步长
 * 抽取随机数，迭代器访问，得到步数所在的candidatecopy，加入待选，删去该question
 *
 * */
public class RouletteWeightedSelectionStrategy implements WeightedSelectionStrategy{
    private final Random random;//为什么构造器传入??

    public RouletteWeightedSelectionStrategy(Random random){
        this.random=random;
    }

    @Override
    public List<Integer> select(List<Question> candidates, Map<Integer,Double> weightById, int count){
        if (count < 0 || count > candidates.size()) {
            throw new IllegalArgumentException("抽题数量必须在 0 到候选题数之间");
        }

        Set<Integer> seenIds = new HashSet<>();
        for (Question question : candidates) {
            int id = question.getId();
            if (!seenIds.add(id)) {
                throw new IllegalArgumentException("候选题 ID 重复：" + id);
            }

            Double weight = weightById.get(id);
            if (weight == null || !Double.isFinite(weight) || weight <= 0) {
                throw new IllegalArgumentException("题目 " + id + " 的权重必须是有限的正数");
            }
        }

        List<Question> candidatesCopy=new ArrayList<>(candidates);
        List<Integer> selectedId=new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double totalWeight = 0.0;
            for (Question question : candidatesCopy) {
                totalWeight += weightById.get(question.getId());
            }
            if (!Double.isFinite(totalWeight)) {
                throw new IllegalArgumentException("候选题的总权重过大");
            }

            double position = random.nextDouble(totalWeight);
            Iterator<Question> iterator = candidatesCopy.iterator();

            while (iterator.hasNext()) {
                Question question = iterator.next();
                double weight = weightById.get(question.getId());

                // 最后一题兜底，避免浮点舍入使本轮漏选。
                if (position < weight || !iterator.hasNext()) {
                    selectedId.add(question.getId());
                    iterator.remove();
                    break;
                }
                position -= weight;
            }
        }
        return selectedId;
    }
}
