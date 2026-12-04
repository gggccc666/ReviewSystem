package reviewsystem.domain.model;
import reviewsystem.infrastructure.json.QuestionJsonReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionTest {
    @Test
    void fillBlankHasNoOptions() {
        Question question = Question.createWithoutChoice(
                1, 4, QuestionType.FILL_BLANK,
                "三元组表记录稀疏矩阵的____元素。",
                "非零", "零元素可以省略。",
                true, true, 2.0);

        assertTrue(question.getOptions().isEmpty());
    }

    @Test
    void rejectsChoiceAnswerMissingFromOptions() {
        Map<String, String> options = Map.of("A", "三元组表", "C", "顺序表");

        assertThrows(IllegalArgumentException.class, () ->
                Question.createChoice(
                        2, 4, "哪种结构可以存储稀疏矩阵？",
                        "B", "三元组表记录非零元素的位置和值。",
                        true, true, 2.0, options));
    }
    @Test
    void loadsFirstFillBlankFromQuestionFile() throws IOException {
        String json = Files.readString(Path.of("data", "question.json"));
        JsonNode first = new ObjectMapper().readTree(json).required(0);

        Question question = Question.createWithoutChoice(
                first.required("id").intValue(),
                first.required("knowledgePointId").intValue(),
                QuestionType.valueOf(first.required("type").asText()),
                first.required("stem").asText(),
                first.required("answer").asText(),
                first.required("explanation").asText(),
                first.required("directKnowledge").booleanValue(),
                first.required("active").booleanValue(),
                first.required("defaultScore").doubleValue());

        assertEquals("是", question.getAnswer());
        assertTrue(question.getOptions().isEmpty());
    }
    @Test
    void readsAllQuestionsFromFile() throws IOException {
        QuestionJsonReader reader = new QuestionJsonReader();

        List<Question> questions = reader.read(
                Path.of("data", "question.json"));

        assertEquals(5, questions.size());
        assertEquals("是", questions.get(0).getAnswer());
    }
}

