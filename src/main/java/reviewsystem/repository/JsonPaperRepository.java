package reviewsystem.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import reviewsystem.domain.model.Paper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

public final class JsonPaperRepository implements PaperRepository {

    private final Path file;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<Integer, Paper> papersById = new LinkedHashMap<>();

    public JsonPaperRepository(Path file) throws IOException {
        this.file = file.toAbsolutePath().normalize();

        if (Files.notExists(this.file)) {
            return;
        }

        List<Paper> papers = mapper.readValue(
                this.file.toFile(), new TypeReference<List<Paper>>() {}
        );
        if (papers == null) {
            throw new IOException("试卷文件应包含 JSON 数组");
        }

        for (Paper paper : papers) {
            if (paper == null || paper.paperId() <= 0) {
                throw new IOException("试卷文件包含无效记录");
            }
            if (papersById.putIfAbsent(paper.paperId(), paper) != null) {
                throw new IOException("试卷文件包含重复 ID " + paper.paperId());
            }
        }
    }

    public long nextAvailablePaperId() {
        return papersById.keySet().stream()
                .mapToLong(Integer::longValue)
                .max()
                .orElse(0L) + 1;
    }

    @Override
    public void insert(Paper paper) {
        int paperId = paper.paperId();
        if (paperId <= 0 || papersById.containsKey(paperId)) {
            throw new IllegalArgumentException("无效或重复的试卷 ID " + paperId);
        }

        Map<Integer, Paper> updated = new LinkedHashMap<>(papersById);
        updated.put(paperId, paper);

        try {
            writePapers(List.copyOf(updated.values()));
        } catch (IOException e) {
            throw new UncheckedIOException("保存试卷 " + paperId + " 失败", e);
        }

        papersById.put(paperId, paper);
    }

    @Override
    public Optional<Paper> findById(int paperId) {
        return Optional.ofNullable(papersById.get(paperId));
    }

    private void writePapers(List<Paper> papers) throws IOException {
        Path directory = file.getParent();
        Files.createDirectories(directory);
        Path temporaryFile = Files.createTempFile(directory, "papers-", ".tmp");

        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(temporaryFile.toFile(), papers);
            Files.move(temporaryFile, file,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }
}