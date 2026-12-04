package reviewsystem.domain.model;

import java.util.List;
public record Paper(int paperId,List<PaperQuestion> questions){
    public Paper{
        questions=List.copyOf(questions);
    }
}