package reviewsystem.service;

import reviewsystem.domain.model.Question;
import reviewsystem.repository.KnowledgeRepository;

import java.util.*;

public final class QuestionBankValidator {

    public void validate(List<Question> questions, KnowledgeRepository knowledgeRepository) {
        for (Question question : questions) {
            int knowledgePointId = question.getKnowledgePointId();

            if (knowledgeRepository.findById(knowledgePointId).isEmpty()) {
                throw new IllegalArgumentException(
                        "题目 " + question.getId()
                                + " 引用的知识点 " + knowledgePointId + " 不存在");
            }
        }
    }
}