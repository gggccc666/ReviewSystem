package reviewsystem.repository;

import java.util.*;
import reviewsystem.domain.model.Question;

public class InMemoryQuestionRepository implements QuestionRepository{
    private final Map<Integer,Question> questionMap=new HashMap<>();

    @Override
    public Optional<Question> findById(int id){
        return Optional.ofNullable(questionMap.get(id));
    }

    @Override
    public List<Question> findAll(){
        return List.copyOf(questionMap.values());
    }

    @Override
    public void insert(Question question){
        int id=question.getId();
        if(questionMap.containsKey(id)){
            throw new IllegalArgumentException("题目已存在");
        }
        questionMap.put(id,question);
    }

    @Override
    public void update(Question question){
        int id=question.getId();
        if(!questionMap.containsKey(id)){
            throw new IllegalArgumentException("题目不存在");
        }
        questionMap.put(id,question);
    }
}
