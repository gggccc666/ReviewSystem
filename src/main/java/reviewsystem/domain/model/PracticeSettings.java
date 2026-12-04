package reviewsystem.domain.model;

import java.util.List;

public record PracticeSettings(int choice, int fillBlank, int subjective, int reviewPercent,
                               List<String> subjects, boolean rotate) {
    public PracticeSettings {
        subjects = List.copyOf(subjects);
        if (choice < 0 || fillBlank < 0 || subjective < 0
                || (long) choice + fillBlank + subjective <= 0) {
            throw new IllegalArgumentException("各题型题量不能为负，总题量必须大于 0");
        }
        if (reviewPercent < 0 || reviewPercent > 100) {
            throw new IllegalArgumentException("错题比例必须在 0～100 之间");
        }
        if (subjects.stream().anyMatch(String::isBlank)
                || subjects.stream().distinct().count() != subjects.size()
                || (rotate && subjects.isEmpty())) {
            throw new IllegalArgumentException("科目须非空且不能重复，轮换须指定科目");
        }
    }

    public static PracticeSettings defaults() {
        return new PracticeSettings(2, 2, 1, 50, List.of(), false);
    }

    public int count(QuestionType type) {
        return switch (type) {
            case CHOICE -> choice;
            case FILL_BLANK -> fillBlank;
            case SUBJECTIVE_ITEM -> subjective;
        };
    }

    public List<String> subjectsFor(long nextPaperId) {
        // 通过下一份试卷的编号推导轮换位置。取消预览不会消耗编号。
        return rotate ? List.of(subjects.get((int) ((nextPaperId - 1) % subjects.size()))) : subjects;
    }
}
