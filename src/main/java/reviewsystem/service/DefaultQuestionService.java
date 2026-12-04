package reviewsystem.service;

import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.QuestionRepository;

import java.util.*;


public class DefaultQuestionService implements QuestionService {
    private QuestionRepository runningRepo;
    public DefaultQuestionService(QuestionRepository repo){
        this.runningRepo=repo;
    }

    @Override
    public Optional<Question> getById(int questionId){
        return runningRepo.findById(questionId);
    }

    /*List<Question> findQuestions(QuestionQuery query);*/

    @Override
    public List<Question> findActiveByType(QuestionType type) {
        List<Question> matches = new ArrayList<>();
        for (Question question : runningRepo.findAll()) {
            if (question.getActive() && question.getType() == type) {
                matches.add(question);
            }
        }
        return matches;
    }

    @Override
    public void addQuestion(Question question){
        runningRepo.insert(question);
    }

    @Override
    public void updateQuestion(Question question){
        runningRepo.update(question);
    }

    @Override
    public void deleteQuestion(int questionId){
        Optional<Question> ques=getById(questionId);
        if(ques.isEmpty()){
            throw new IllegalArgumentException("删除题目时,题目为空");
        }
        Question question=ques.get();
        runningRepo.update(question.withActive(false));
    }


}
