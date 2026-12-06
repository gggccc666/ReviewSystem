package reviewsystem.infrastructure.file;

import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PaperQuestion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardOpenOption;

public final class PaperFileWriter {

    public String renderPaper(Paper paper) {
        StringBuilder text = new StringBuilder();
        text.append("试卷 ID ").append(paper.paperId()).append("\n\n");

        for (PaperQuestion question : paper.questions()) {
            text.append(question.questionNumber()).append(". ")
                    .append(question.stem())
                    .append("（").append(question.score()).append(" 分）\n");

            question.options().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(option -> text.append("   ")
                            .append(option.getKey()).append(". ")
                            .append(option.getValue()).append('\n'));

            text.append('\n');
        }

        return text.toString();
    }

    public void exportPaper(Paper paper, Path outputPath) throws IOException {
        Path target = outputPath.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Files.writeString(target, renderPaper(paper), StandardCharsets.UTF_8);
    }

    public String renderAnswer(Paper paper) {
        StringBuilder text = new StringBuilder();
        text.append("试卷 ID ").append(paper.paperId()).append("\n\n");

        for (PaperQuestion question : paper.questions()) {
            text.append(question.questionNumber()).append(". ")
                    .append(question.answer()).append('\n');

            String explanation = question.explanation();
            if (explanation != null && !explanation.isBlank()) {
                text.append("解析：").append(explanation).append('\n');
            }

            text.append('\n');
        }

        return text.toString();
    }

    public void exportAnswer(Paper paper, Path outputPath) throws IOException {
        Path target = outputPath.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Files.writeString(target, renderAnswer(paper), StandardCharsets.UTF_8);
    }

    public String renderSubmission(Paper paper) {
        StringBuilder text = new StringBuilder();
        text.append("PaperID: ").append(paper.paperId()).append('\n');

        for (PaperQuestion question : paper.questions()) {
            text.append(question.questionNumber()).append(':').append('\n');
        }

        return text.toString();
    }

    public boolean exportSubmission(Paper paper, Path outputPath) throws IOException {
        Path target = outputPath.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());

        try {
            Files.writeString(target, renderSubmission(paper), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return true;
        } catch (FileAlreadyExistsException e) {
            if (!Files.isRegularFile(target)) {
                throw e;
            }
            return false;
        }
    }
}