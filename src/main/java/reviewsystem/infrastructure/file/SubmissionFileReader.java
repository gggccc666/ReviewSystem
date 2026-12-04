package reviewsystem.infrastructure.file;

import reviewsystem.domain.model.Submission;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SubmissionFileReader {

    public Submission read(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("答题卡为空");
        }

        String header = lines.get(0);
        if (header.startsWith("\uFEFF")) {
            header = header.substring(1);
        }
        header = header.strip();

        int separator = separatorIndex(header);
        if (separator < 0 || !header.substring(0, separator).strip().equals("PaperID")) {
            throw new IllegalArgumentException("答题卡首行应为 PaperID: 试卷ID");
        }
        int paperId = parsePositiveInt(header.substring(separator + 1), "试卷 ID");

        Map<Integer, String> answers = new HashMap<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }

            int lineNumber = i + 1;
            separator = separatorIndex(line);
            if (separator < 0) {
                throw new IllegalArgumentException("第 " + lineNumber + " 行应填写为 题号: 答案");
            }

            int questionNumber = parsePositiveInt(
                    line.substring(0, separator), "第 " + lineNumber + " 行的题号"
            );
            String answer = line.substring(separator + 1).strip();
            if (answers.putIfAbsent(questionNumber, answer) != null) {
                throw new IllegalArgumentException("答题卡有重复题号 " + questionNumber);
            }
        }

        return new Submission(paperId, answers);
    }

    private static int separatorIndex(String line) {
        return line.replace('：', ':').indexOf(':');
    }

    private static int parsePositiveInt(String value, String label) {
        int number;
        try {
            number = Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + "必须是正整数", e);
        }
        if (number <= 0) {
            throw new IllegalArgumentException(label + "必须是正整数");
        }
        return number;
    }
}