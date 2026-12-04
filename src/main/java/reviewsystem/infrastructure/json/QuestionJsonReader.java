package reviewsystem.infrastructure.json;
import reviewsystem.domain.model.QuestionType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import reviewsystem.domain.model.Question;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.io.IOException;


public class QuestionJsonReader {
    private final ObjectMapper mapper=new ObjectMapper();

    private static class JsonReaderHelper{
        private static int readInt(JsonNode node, String field) {
            JsonNode value = node.required(field);

            if (!value.isIntegralNumber() || !value.canConvertToInt()) {
                throw new IllegalArgumentException(
                        field + " 必须是 int 范围内的整数");
            }

            return value.intValue();
        }

        private static String readString(JsonNode node, String field) {
            JsonNode value = node.required(field);

            if (!value.isTextual()) {
                throw new IllegalArgumentException(field + " 必须是字符串");
            }

            return value.textValue();
        }

        private static boolean readBoolean(JsonNode node, String field) {
            JsonNode value = node.required(field);

            if (!value.isBoolean()) {
                throw new IllegalArgumentException(field + " 必须是布尔值");
            }

            return value.booleanValue();
        }

        private static double readDouble(JsonNode node, String field) {
            JsonNode value = node.required(field);

            if (!value.isNumber()) {
                throw new IllegalArgumentException(field + " 必须是数字");
            }

            double result = value.doubleValue();
            if (!Double.isFinite(result)) {
                throw new IllegalArgumentException(field + " 必须是有限数值");
            }

            return result;
        }
    }
    private Question getQuestion(JsonNode node) {
        if (!node.isObject()) {
            throw new IllegalArgumentException("每条题目记录必须是 JSON 对象");
        }

        int id = JsonReaderHelper.readInt(node, "id");
        int knowledgePointId = JsonReaderHelper.readInt(node, "knowledgePointId");

        String typeName = JsonReaderHelper.readString(node, "type");
        QuestionType type;
        try {
            type = QuestionType.valueOf(typeName);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "题目 " + id + " 的 type 不支持：" + typeName,
                    exception);
        }

        boolean directKnowledge = JsonReaderHelper.readBoolean(node, "directKnowledge");
        boolean active = JsonReaderHelper.readBoolean(node, "active");
        String stem = JsonReaderHelper.readString(node, "stem");
        String answer = JsonReaderHelper.readString(node, "answer");
        String explanation = JsonReaderHelper.readString(node, "explanation");
        double defaultScore = JsonReaderHelper.readDouble(node, "defaultScore");

        if (type == QuestionType.CHOICE) {
            JsonNode options = node.required("options");

            if (!options.isObject()) {
                throw new IllegalArgumentException(
                        "题目 " + id + " 的 options 必须是对象");
            }

            Map<String, String> optionsMap = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> option : options.properties()) {
                String key = option.getKey();
                String content = JsonReaderHelper.readString(options, key);
                optionsMap.put(key, content);
            }

            return Question.createChoice(
                    id, knowledgePointId, stem, answer, explanation,
                    directKnowledge, active, defaultScore, optionsMap);
        }

        return Question.createWithoutChoice(
                id, knowledgePointId, type, stem, answer, explanation,
                directKnowledge, active, defaultScore);
    }


    public List<Question> read(Path path) throws IOException {
        String json = Files.readString(path);
        JsonNode root = mapper.readTree(json);
        List<Question> questions = new ArrayList<>();
        // 检查 JSON 根节点是否为数组
        if (root == null || !root.isArray()) {
            throw new IOException("题库 JSON 格式错误：根节点必须是数组");
        }
        Set<Integer> ids=new HashSet<>();
        for (JsonNode node : root) {
            Question question = getQuestion(node);
            if(!ids.add(question.getId())){
                throw new IllegalArgumentException("题目id重复，请检查题库");
            }
            questions.add(question);
        }
        return questions;
    }
}
