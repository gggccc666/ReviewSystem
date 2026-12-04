package reviewsystem.repository;

import reviewsystem.domain.model.Paper;
import java.util.Optional;

public interface PaperRepository {
    void insert(Paper paper);
    Optional<Paper> findById(int paperId);
}
