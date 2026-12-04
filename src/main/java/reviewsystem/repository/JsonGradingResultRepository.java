package reviewsystem.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import reviewsystem.domain.model.GradingResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;

public final class JsonGradingResultRepository {

    private final Path directory;
    private final ObjectMapper mapper = new ObjectMapper();

    public JsonGradingResultRepository(Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
    }

    public Optional<GradingResult> findByPaperId(int paperId) throws IOException {
        Path file = resultPath(paperId);
        try (var input = Files.newInputStream(file)) {
            GradingResult result = mapper.readValue(input, GradingResult.class);
            if (result == null || result.paperId() != paperId) {
                throw new IOException("成绩文件中的试卷 ID 无效");
            }
            return Optional.of(result);
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }

    public java.util.List<Integer> findSavedPaperIds() throws IOException {
        // 只读取正式成绩文件，忽略写入过程中创建的临时文件。
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.matches("[1-9][0-9]{0,9}\\.json"))
                    .map(name -> Long.parseLong(name.substring(0, name.length() - 5)))
                    .filter(id -> id <= Integer.MAX_VALUE)
                    .map(Long::intValue)
                    .sorted()
                    .toList();
        } catch (NoSuchFileException e) {
            return java.util.List.of();
        }
    }

    public void insert(GradingResult result) throws IOException {
        Path target = resultPath(result.paperId());
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "result-", ".tmp");

        try {
            mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), result);
            Files.move(temporary, target);
        } catch (IOException failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private Path resultPath(int paperId) {
        if (paperId <= 0) {
            throw new IllegalArgumentException("试卷 ID 必须为正整数");
        }
        return directory.resolve(paperId + ".json");
    }
}