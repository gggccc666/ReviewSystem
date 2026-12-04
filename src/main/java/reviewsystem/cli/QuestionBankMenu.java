package reviewsystem.cli;

import reviewsystem.domain.model.Question;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.repository.QuestionRepository;

import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

final class QuestionBankMenu {
    private QuestionBankMenu() {}

    static void run(Scanner input, PrintStream out, QuestionRepository repository) {
        while (input.hasNextLine()) {
            out.println("题库（所有本地账户共享） 1. 列表  2. 查看  3. 录入  4. 修改  5. 删除  0. 返回");
            try {
                switch (input.nextLine().strip()) {
                    case "0" -> { return; }
                    case "1" -> repository.findAll().forEach(q -> out.printf(
                            "%d %s %s %s%n", q.getId(), q.getType(),
                            q.getActive() ? "启用" : "停用", q.getStem()));
                    case "2" -> {
                        Question q = find(repository, readId(input, out));
                        out.printf("ID %d，知识点 %d，%s，%s 分，%s，直接知识题 %s%n",
                                q.getId(), q.getKnowledgePointId(), q.getType(), q.getDefaultScore(),
                                q.getActive() ? "启用" : "停用", q.getDirectKnowledge());
                        out.println(q.getStem());
                        q.getOptions().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                                .forEach(option -> out.println(option.getKey() + ". " + option.getValue()));
                        out.println("答案：" + q.getAnswer());
                        out.println("解析：" + q.getExplanation());
                    }
                    case "3" -> {
                        int id = readId(input, out);
                        repository.insert(readQuestion(input, out, id, true));
                        out.println("已录入");
                    }
                    case "4" -> {
                        Question old = find(repository, readId(input, out));
                        out.println("请填写修改后的完整题目");
                        repository.update(readQuestion(input, out, old.getId(), old.getActive()));
                        out.println("已修改");
                    }
                    case "5" -> {
                        Question old = find(repository, readId(input, out));
                        if (prompt(input, out, "输入 y 确认停用题目").equalsIgnoreCase("y")) {
                            // 逻辑删除保留题目 ID，已生成的试卷也有独立快照。
                            repository.update(old.withActive(false));
                            out.println("已停用");
                        }
                    }
                    default -> out.println("请输入菜单中的编号");
                }
            } catch (NoSuchElementException e) {
                return;
            } catch (IllegalArgumentException | UncheckedIOException e) {
                out.println("操作失败：" + e.getMessage());
            }
        }
    }

    private static Question readQuestion(Scanner input, PrintStream out, int id, boolean active) {
        int knowledgeId = Integer.parseInt(prompt(input, out, "知识点 ID"));
        var type = QuestionType.valueOf(prompt(input, out, "题型 CHOICE / FILL_BLANK / SUBJECTIVE_ITEM")
                .toUpperCase(Locale.ROOT));
        String stem = prompt(input, out, "题干");
        var options = new LinkedHashMap<String, String>();
        if (type == QuestionType.CHOICE) {
            int count = Integer.parseInt(prompt(input, out, "选项数量（2～26）"));
            if (count < 2 || count > 26) {
                throw new IllegalArgumentException("选项数量必须为 2～26");
            }
            for (int index = 0; index < count; index++) {
                String label = Character.toString('A' + index);
                String content = prompt(input, out, "选项 " + label);
                if (content.isBlank()) {
                    throw new IllegalArgumentException("选项内容不能为空");
                }
                options.put(label, content);
            }
        }
        String answer = prompt(input, out, "答案（选择题填写选项字母）");
        String explanation = prompt(input, out, "解析（可留空）");
        double score = Double.parseDouble(prompt(input, out, "默认分值"));
        String direct = prompt(input, out, "是否为直接知识题（y/n）").toLowerCase(Locale.ROOT);
        if (!direct.equals("y") && !direct.equals("n")) {
            throw new IllegalArgumentException("请输入 y 或 n");
        }
        return type == QuestionType.CHOICE
                ? Question.createChoice(id, knowledgeId, stem, answer.toUpperCase(Locale.ROOT),
                        explanation, direct.equals("y"), active, score, options)
                : Question.createWithoutChoice(id, knowledgeId, type, stem, answer,
                        explanation, direct.equals("y"), active, score);
    }

    private static int readId(Scanner input, PrintStream out) {
        return Integer.parseInt(prompt(input, out, "题目 ID"));
    }

    private static Question find(QuestionRepository repository, int id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("未找到题目 " + id));
    }

    private static String prompt(Scanner input, PrintStream out, String label) {
        out.println(label);
        return input.nextLine().strip();
    }
}
