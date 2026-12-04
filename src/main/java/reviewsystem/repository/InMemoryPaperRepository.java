package reviewsystem.repository;

import reviewsystem.domain.model.Paper;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryPaperRepository implements PaperRepository{
    Map<Integer,Paper> paperById=new HashMap<>();

    public void insert(Paper paper){
        int paperId=paper.paperId();
        if(paperById.containsKey(paperId)){
            throw new IllegalArgumentException("试卷已存在");
        }
        paperById.put(paper.paperId(),paper);
    }
    public Optional<Paper> findById(int paperId){
        return Optional.ofNullable(paperById.get(paperId));
    }
}
