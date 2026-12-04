package reviewsystem.service;

import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.repository.KnowledgeRepository;

import java.util.*;

public class QuestionWeightCalculator {
    public Map<Integer,Double> calculate(List<Question> candidates, KnowledgeRepository knowledgeRepository,
                                         Map<Integer,Double> weaknessByKnowledgePointId){
        Map<Integer,Double> finalWeight=new HashMap<Integer,Double>();
        for(Question candidate:candidates){
            int knowledgeId=candidate.getKnowledgePointId();
            Optional<KnowledgePoint> knowledge=knowledgeRepository.findById(knowledgeId);
            if(knowledge.isEmpty()){
                throw new IllegalArgumentException("题目"+candidate.getId()+"的知识点"+knowledgeId+"不存在");
            }
            double globalWeight=knowledge.get().getGlobalWeight();
            Double weakness = weaknessByKnowledgePointId.getOrDefault(knowledgeId, 5.0);
            if (weakness == null || !Double.isFinite(weakness)
                    || weakness < 0.0 || weakness > 10.0) {
                throw new IllegalArgumentException(
                        "知识点 " + knowledgeId + " 的薄弱程度必须是 [0, 10] 内的有限数值");
            }
            finalWeight.put(candidate.getId(), calculateFinalWeight(globalWeight, weakness));
        }
        return finalWeight;
    }
    private double calculateFinalWeight(double globalWeight,double weakness){
        // 薄弱值除以 10 后与重要程度处于同一尺度。最小权重让每道候选题都有机会被抽中。
        return Math.max(0.01,(globalWeight+weakness/10)/2);
    }
}
