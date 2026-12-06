
package reviewsystem.infrastructure.mybatis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

final class JsonColumns {
    private static final ObjectMapper JSON = new ObjectMapper();

    static String write(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法写入 JSON 列", e);
        }
    }

    static Map<String, String> options(String value) {
        return read(value, new TypeReference<>() {});
    }

    static List<String> subjects(String value) {
        return read(value, new TypeReference<>() {});
    }

    private static <T> T read(String value, TypeReference<T> type) {
        try {
            return JSON.readValue(value, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("数据库 JSON 列格式无效", e);
        }
    }

    private JsonColumns() {}
}
