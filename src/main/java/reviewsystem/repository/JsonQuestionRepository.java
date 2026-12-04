package reviewsystem.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import reviewsystem.domain.model.Question;
import reviewsystem.infrastructure.json.QuestionJsonReader;
import reviewsystem.service.QuestionBankValidator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JsonQuestionRepository implements QuestionRepository {
    private final Path file;
    private final KnowledgeRepository knowledge;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<Integer, Question> questions = new LinkedHashMap<>();

    public JsonQuestionRepository(Path file, KnowledgeRepository knowledge) throws IOException {
        this.file = file.toAbsolutePath();
        this.knowledge = knowledge;
        var loaded = new QuestionJsonReader().read(file);
        new QuestionBankValidator().validate(loaded, knowledge);
        loaded.forEach(question -> questions.put(question.getId(), question));
    }

    @Override
    public Optional<Question> findById(int id) {
        return Optional.ofNullable(questions.get(id));
    }

    @Override
    public List<Question> findAll() {
        return List.copyOf(questions.values());
    }

    @Override
    public void insert(Question question) {
        if (questions.containsKey(question.getId())) {
            throw new IllegalArgumentException("题目 ID 已存在");
        }
        save(question);
    }

    @Override
    public void update(Question question) {
        if (!questions.containsKey(question.getId())) {
            throw new IllegalArgumentException("题目不存在");
        }
        save(question);
    }

    private void save(Question question) {
        Map<Integer, Question> updated = new LinkedHashMap<>(questions);
        updated.put(question.getId(), question);
        var snapshot = List.copyOf(updated.values());
        new QuestionBankValidator().validate(snapshot, knowledge);

        // 写完临时文件后再替换题库。保存失败时，内存仍使用原来的题库。
        try {
            Path temporary = Files.createTempFile(file.getParent(), "questions-", ".tmp");
            try {
                mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), snapshot);
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("保存题库失败：" + e.getMessage(), e);
        }
        questions.put(question.getId(), question);
    }
}
