package reviewsystem.cli;
import reviewsystem.domain.model.KnowledgePoint;
import reviewsystem.infrastructure.json.KnowledgePointJsonReader;
import reviewsystem.repository.InMemoryKnowledgeRepository;
import reviewsystem.repository.JsonQuestionRepository;
import reviewsystem.repository.KnowledgeRepository;
import reviewsystem.repository.QuestionRepository;
import reviewsystem.service.DefaultKnowledgeService;
import reviewsystem.service.KnowledgeService;
import reviewsystem.domain.model.Paper;
import reviewsystem.domain.model.PracticeSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import reviewsystem.domain.model.PaperQuestion;
import reviewsystem.service.GradingService;
import reviewsystem.domain.model.Submission;
import reviewsystem.infrastructure.file.SubmissionFileReader;
import reviewsystem.domain.model.PaperGenerationPreview;
import reviewsystem.domain.model.QuestionType;
import reviewsystem.domain.model.strategy.RouletteWeightedSelectionStrategy;
import reviewsystem.repository.JsonPaperRepository;
import reviewsystem.service.DefaultQuestionService;
import reviewsystem.service.PaperService;
import reviewsystem.service.QuestionWeightCalculator;
import reviewsystem.infrastructure.file.PaperFileWriter;
import reviewsystem.domain.model.GradingResult;
import reviewsystem.repository.JsonGradingResultRepository;
import reviewsystem.service.StatisticsService;
import reviewsystem.service.LocalAccountService;

import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.LinkedHashMap;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;
import java.io.PrintStream;


/**
 * 运行命令:先mvn compile
 * 再
 * java -cp ".\target\classes;.\target\dependency\*" reviewsystem.cli.ReviewApplication
 */
public final class ReviewApplication {
    public static void main(String[] args) {
        System.out.println("ReviewSystem V1.0");

        KnowledgeRepository knowledgeRepository = new InMemoryKnowledgeRepository();
        Path dataFile = Path.of("data", "knowledge-points.json");

        try {
            for (KnowledgePoint point : new KnowledgePointJsonReader().read(dataFile)) {
                knowledgeRepository.insert(point);
            }

            dataFile = Path.of("data", "question.json");
            QuestionRepository questionRepository = new JsonQuestionRepository(dataFile, knowledgeRepository);

            System.out.println("已加载 " + questionRepository.findAll().size() + " 道题");
            Scanner scanner = new Scanner(System.in, Charset.forName("GBK"));
            runAccounts(scanner, System.out, knowledgeRepository, questionRepository);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("启动失败（" + dataFile + "）：" + e.getMessage());
        }
    }
    /**
     * 读取一行科目名称，查询后输出结果。
     * 注入输入、输出和服务后，测试可提供模拟输入并捕获输出。
     * @param scanner 输入来源，调用方需提供至少一行输入
     * @param out 输出目标，可为终端或测试中的内存缓冲区
     * @param service 查询知识点的业务服务
     */
    static void run(Scanner scanner,PrintStream out,KnowledgeService service){
        out.print("请输入待查找科目名称:");
        String subject=scanner.nextLine().strip();
        out.println();

        List<KnowledgePoint> points = service.findBySubject(subject);
        if(points.isEmpty()){
            out.print("未找到");
        }
        else {
            out.print("查找结果如下:");
            for (KnowledgePoint kp : points) {
                out.print(kp.getName()+"  ");
            }
        }
    }
    private record Workspace(Path data, Path exports, String username) {
        boolean isLegacy() {
            return username == null;
        }
    }

    private static void runAccounts(Scanner scanner, PrintStream out,
                                    KnowledgeRepository knowledge, QuestionRepository questions) {
        var accounts = new LocalAccountService(Path.of("data", "accounts"));
        var knowledgeService = new DefaultKnowledgeService(knowledge);
        while (true) {
            out.println("1. 登录  2. 注册  3. 查看旧记录  0. 退出");
            if (!scanner.hasNextLine()) {
                return;
            }
            String command = scanner.nextLine().strip();
            try {
                Workspace workspace;
                switch (command) {
                    case "0" -> { return; }
                    case "3" -> workspace = new Workspace(Path.of("data"), Path.of("exports"), null);
                    case "1", "2" -> {
                        out.println("请输入用户名");
                        if (!scanner.hasNextLine()) {
                            return;
                        }
                        String username = accounts.normalizeUsername(scanner.nextLine());
                        out.println("请输入密码（本地演示模式，输入会显示）");
                        if (!scanner.hasNextLine()) {
                            return;
                        }
                        char[] password = scanner.nextLine().toCharArray();
                        try {
                            if (command.equals("2")) {
                                accounts.register(username, password);
                                out.println("注册成功，请登录");
                                continue;
                            }
                            if (!accounts.authenticate(username, password)) {
                                out.println("用户名或密码错误");
                                continue;
                            }
                        } finally {
                            java.util.Arrays.fill(password, '\0');
                        }
                        // 每次登录重新装载当前账户的试卷仓库，退出后丢弃该会话。
                        Path data = Path.of("data", "users", username);
                        workspace = new Workspace(data, data.resolve("exports"), username);
                    }
                    default -> {
                        out.println("请输入菜单中的编号");
                        continue;
                    }
                }
                var papers = new JsonPaperRepository(workspace.data().resolve("papers.json"));
                var paperService = new PaperService(
                        new DefaultQuestionService(questions), knowledge,
                        new QuestionWeightCalculator(), new RouletteWeightedSelectionStrategy(new Random()),
                        () -> Math.toIntExact(papers.nextAvailablePaperId()), papers);
                runMenu(scanner, out, knowledgeService, paperService, workspace, questions, papers, knowledge);
            } catch (java.nio.file.FileAlreadyExistsException e) {
                out.println("用户名已存在");
            } catch (IOException | IllegalArgumentException | IllegalStateException e) {
                out.println("操作失败：" + e.getMessage());
            }
        }
    }

    private static void runMenu(
            Scanner scanner, PrintStream out,
            KnowledgeService knowledgeService, PaperService paperService, Workspace workspace, QuestionRepository questions, JsonPaperRepository papers, KnowledgeRepository knowledge
    ) {
        while (true) {
            out.println(workspace.isLegacy()
                    ? "旧记录  3. 查询试卷  5. 查询成绩  0. 返回"
                    : "个人主页  1. 查询知识点  2. 生成试卷  3. 查询试卷  4. 导出试卷文件  5. 评分  6. 个人信息  7. 题库管理  8. 练习设置  0. 退出登录");
            if (!scanner.hasNextLine()) {
                return;
            }

            String command = scanner.nextLine().strip();
            if (workspace.isLegacy() && !Set.of("0", "3", "5").contains(command)) {
                out.println("请输入旧记录菜单中的编号");
                continue;
            }
            try {
                switch (command) {
                    case "0" -> { return; }
                    case "1" -> {
                        if (!scanner.hasNextLine()) {
                            return;
                        }
                        out.println("请输入科目");
                        String subject = scanner.nextLine().strip();
                        out.println("请输入章节（直接回车查询整个科目）");
                        if (!scanner.hasNextLine()) {
                            return;
                        }
                        String chapter = scanner.nextLine().strip();
                        var points = knowledgeService.findBySubject(subject).stream()
                                .filter(point -> chapter.isEmpty() || point.getChapter().equals(chapter))
                                .toList();
                        if (points.isEmpty()) {
                            out.println("未找到知识点");
                        }
                        points.forEach(point -> out.printf("%d %s / %s / %s%n",
                                point.getId(), point.getSubject(), point.getChapter(), point.getName()));
                        out.println();
                    }
                    case "2" -> generatePaper(scanner, out, paperService, workspace, papers.nextAvailablePaperId());
                    case "3" -> findPaper(scanner, out, paperService);
                    case "4" -> exportPaper(scanner, out, paperService, workspace);
                    case "5" -> readSubmission(scanner, out, paperService, workspace);
                    case "8" -> editSettings(scanner, out, workspace, knowledgeService);
                    case "7" -> QuestionBankMenu.run(scanner, out, questions);
                    case "6" -> printProfile(out, workspace, paperService, knowledge);
                    default -> out.println("请输入菜单中的编号");
                }
            } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
                out.println("操作失败：" + e.getMessage());
            }
        }
    }

    private static void generatePaper(Scanner scanner, PrintStream out, PaperService paperService, Workspace workspace, long nextPaperId) {
        out.println("直接回车按练习设置组卷，或输入单一题型和题量，例如 CHOICE 2");
        out.println("题型可选 CHOICE、FILL_BLANK、SUBJECTIVE_ITEM");
        if (!scanner.hasNextLine()) {
            return;
        }

        String line = scanner.nextLine().strip();
        if (line.isEmpty()) {
            generateConfiguredPaper(scanner, out, paperService, workspace, nextPaperId);
            return;
        }
        String[] input = line.split("\\s+");
        if (input.length != 2) {
            out.println("请输入一个题型和一个题量");
            return;
        }

        QuestionType type = QuestionType.valueOf(input[0].toUpperCase(Locale.ROOT));
        int count = Integer.parseInt(input[1]);
        PaperGenerationPreview preview = paperService.preview(type, count, loadPracticeHistory(paperService, workspace).weakness());

        out.printf("请求 %d 道，实际抽中 %d 道。题目 ID %s%n",
                preview.requestedCount(), preview.actualCount(), preview.selectedQuestionIds());
        out.println("输入 y 确认生成，其他输入取消");

        if (scanner.hasNextLine() && scanner.nextLine().strip().equalsIgnoreCase("y")) {
            printPaper(paperService.confirmGeneration(preview), out);
        }
    }

    private static PracticeSettings readSettings(Workspace workspace) {
        try {
            Path file = workspace.data().resolve("practice-settings.json");
            if (Files.notExists(file)) {
                return PracticeSettings.defaults();
            }
            PracticeSettings settings = new ObjectMapper().readValue(file.toFile(), PracticeSettings.class);
            if (settings == null) {
                throw new IOException("练习设置为空");
            }
            return settings;
        } catch (IOException e) {
            throw new UncheckedIOException("读取练习设置失败：" + e.getMessage(), e);
        }
    }

    private static void editSettings(Scanner scanner, PrintStream out, Workspace workspace,
                                     KnowledgeService knowledge) {
        var settings = readSettings(workspace);
        out.printf("当前题量 %d %d %d，错题比例 %d%%，科目 %s，轮换 %s%n",
                settings.choice(), settings.fillBlank(), settings.subjective(), settings.reviewPercent(),
                settings.subjects(), settings.rotate());
        out.println("输入四个整数：选择题量 填空题量 主观题量 错题百分比。回车取消");
        if (!scanner.hasNextLine()) {
            return;
        }
        String line = scanner.nextLine().strip();
        if (line.isEmpty()) {
            return;
        }
        String[] numbers = line.split("\\s+");
        if (numbers.length != 4) {
            throw new IllegalArgumentException("请输入四个整数");
        }
        out.println("输入科目全名，用逗号分隔。回车表示全科");
        if (!scanner.hasNextLine()) {
            return;
        }
        String subjectLine = scanner.nextLine().strip();
        List<String> subjects = subjectLine.isEmpty() ? List.of()
                : java.util.Arrays.stream(subjectLine.split("[,，]", -1)).map(String::strip).toList();
        for (String subject : subjects) {
            if (knowledge.findBySubject(subject).isEmpty()) {
                throw new IllegalArgumentException("未找到科目 " + subject);
            }
        }
        out.println("输入 y 开启轮换，输入 n 关闭轮换");
        if (!scanner.hasNextLine()) {
            return;
        }
        String mode = scanner.nextLine().strip().toLowerCase(Locale.ROOT);
        if (!mode.equals("y") && !mode.equals("n")) {
            throw new IllegalArgumentException("请输入 y 或 n");
        }
        var updated = new PracticeSettings(Integer.parseInt(numbers[0]), Integer.parseInt(numbers[1]),
                Integer.parseInt(numbers[2]), Integer.parseInt(numbers[3]), subjects, mode.equals("y"));
        try {
            Files.createDirectories(workspace.data());
            Path temporary = Files.createTempFile(workspace.data(), "practice-", ".tmp");
            try {
                new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), updated);
                Files.move(temporary, workspace.data().resolve("practice-settings.json"),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("保存练习设置失败：" + e.getMessage(), e);
        }
        out.println("练习设置已保存");
    }

    private static void generateConfiguredPaper(Scanner scanner, PrintStream out, PaperService service,
                                                Workspace workspace, long nextPaperId) {
        var settings = readSettings(workspace);
        var subjects = settings.subjectsFor(nextPaperId);
        var history = loadPracticeHistory(service, workspace);
        List<PaperGenerationPreview> previews = new ArrayList<>();
        out.println("本卷科目：" + (subjects.isEmpty() ? "全科" : subjects));
        for (QuestionType type : QuestionType.values()) {
            int count = settings.count(type);
            if (count > 0) {
                var preview = service.preview(type, count, subjects, settings.reviewPercent(),
                        history.mistakes(), history.weakness());
                previews.add(preview);
                out.printf("%s 请求 %d 道，实际 %d 道%n", type, count, preview.actualCount());
            }
        }
        if (previews.stream().noneMatch(preview -> preview.actualCount() > 0)) {
            out.println("本次没有可用题目，请调整科目或题量");
            return;
        }
        out.println("输入 y 确认生成，其他输入取消");
        if (scanner.hasNextLine() && scanner.nextLine().strip().equalsIgnoreCase("y")) {
            printPaper(service.confirmGeneration(previews), out);
        }
    }

    private record PracticeHistory(Map<Integer, Double> weakness, Set<Integer> mistakes) {}

    private static PracticeHistory loadPracticeHistory(PaperService paperService, Workspace workspace) {
        var repository = new JsonGradingResultRepository(workspace.data().resolve("results"));
        var statistics = new StatisticsService();
        Map<Integer, Double> weakness = new LinkedHashMap<>();
        Set<Integer> mistakes = new HashSet<>();
        try {
            // 按试卷编号回放正式成绩。薄弱值由历史推导，重复查看成绩不会重复记账。
            for (int paperId : repository.findSavedPaperIds()) {
                Paper paper = paperService.getById(paperId).orElseThrow(
                        () -> new IllegalStateException("成绩对应的试卷不存在：" + paperId));
                var result = repository.findByPaperId(paperId);
                result.ifPresent(saved -> {
                    statistics.updateWeakness(weakness, paper, saved);
                    // 最新一份包含此题的正式成绩决定它是否属于错题。
                    for (PaperQuestion question : paper.questions()) {
                        Double earned = saved.scoresByQuestionNumber().get(question.questionNumber());
                        if (earned != null && earned < question.score()) {
                            mistakes.add(question.questionId());
                        } else if (earned != null) {
                            mistakes.remove(question.questionId());
                        }
                    }
                });
            }
            return new PracticeHistory(weakness, mistakes);
        } catch (IOException e) {
            throw new UncheckedIOException("无法读取复习历史：" + e.getMessage(), e);
        }
    }

    private static void findPaper(Scanner scanner, PrintStream out, PaperService paperService) {
        out.println("请输入试卷 ID");
        if (!scanner.hasNextLine()) {
            return;
        }

        int paperId = Integer.parseInt(scanner.nextLine().strip());
        paperService.getById(paperId).ifPresentOrElse(
                paper -> printPaper(paper, out),
                () -> out.println("未找到试卷 " + paperId)
        );
    }

    private static void printPaper(Paper paper, PrintStream out) {
        out.println("试卷 ID " + paper.paperId());
        for (var question : paper.questions()) {
            out.printf("%d. %s（%s 分）%n",
                    question.questionNumber(), question.stem(), question.score());
        }
    }

    private static void exportPaper(
            Scanner scanner, PrintStream out, PaperService paperService, Workspace workspace
    ) {
        out.println("请输入要导出的试卷 ID");
        if (!scanner.hasNextLine()) {
            return;
        }

        int paperId = Integer.parseInt(scanner.nextLine().strip());
        var savedPaper = paperService.getById(paperId);
        if (savedPaper.isEmpty()) {
            out.println("未找到试卷 " + paperId);
            return;
        }

        Path directory = workspace.exports().resolve(Integer.toString(paperId));
        Paper paper = savedPaper.orElseThrow();
        PaperFileWriter writer = new PaperFileWriter();

        try {
            writer.exportPaper(paper, directory.resolve("paper.txt"));
            writer.exportAnswer(paper, directory.resolve("answer.txt"));
            boolean created = writer.exportSubmission(paper, directory.resolve("submission.txt"));

            out.println("试卷文件目录 " + directory.toAbsolutePath());
            out.println(created ? "已生成答题模板" : "已保留现有答题文件");
        } catch (IOException e) {
            throw new UncheckedIOException("导出试卷 " + paperId + " 失败", e);
        }
    }

    private static void readSubmission(
            Scanner scanner, PrintStream out, PaperService paperService, Workspace workspace
    ) {
        out.println("请输入要读取答题卡的试卷 ID");
        if (!scanner.hasNextLine()) {
            return;
        }

        int paperId = Integer.parseInt(scanner.nextLine().strip());
        Paper paper = paperService.getById(paperId).orElseThrow(
                () -> new IllegalArgumentException("未找到试卷 " + paperId)
        );
        JsonGradingResultRepository resultRepository =
                new JsonGradingResultRepository(workspace.data().resolve("results"));

        try {
            var existing = resultRepository.findByPaperId(paperId);
            if (existing.isPresent()) {
                GradingResult result = existing.orElseThrow();
                out.printf("试卷 %d 已正式评分，总分 %.2f / %.2f%n",
                        paperId, result.totalEarned(), result.totalMax());
                if (result.submittedAt() != null) {
                    out.printf("提交时间（UTC）%s%n", result.submittedAt());
                }
                printObjectiveReview(out, paper, Map.of(), result.scoresByQuestionNumber());
                printKnowledgeScores(out, paper, result);
                return;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("读取正式成绩失败", e);
        }
        if (workspace.isLegacy()) {
            out.println("这份旧试卷没有正式成绩");
            return;
        }
        Path path = workspace.exports().resolve(Integer.toString(paperId)).resolve("submission.txt");

        Submission submission;
        try {
            submission = new SubmissionFileReader().read(path);
        } catch (IOException e) {
            throw new UncheckedIOException("无法读取答题卡 " + path, e);
        }

        if (submission.paperId() != paperId) {
            throw new IllegalArgumentException("答题卡的 PaperID 与所选试卷不一致");
        }

        Set<Integer> expectedNumbers = paper.questions().stream()
                .map(question -> question.questionNumber())
                .collect(Collectors.toSet());
        Map<Integer, String> answers = submission.answersByQuestionNumber();
        if (!expectedNumbers.equals(answers.keySet())) {
            throw new IllegalArgumentException("答题卡题号与试卷不一致，请保留每道题的题号行");
        }

        long answeredCount = answers.values().stream()
                .filter(answer -> !answer.isBlank())
                .count();
        out.printf("已读取试卷 %d 的答题卡，已答 %d/%d 道%n",
                paperId, answeredCount, expectedNumbers.size());
        GradingService.ObjectiveScore score =
                new GradingService().gradeObjectiveQuestions(paper, submission);

        out.printf("客观题得分 %s / %s%n", score.earnedScore(), score.maxScore());
        printObjectiveReview(out, paper, answers, score.scoresByQuestionNumber());
        // 纯客观题也需要确认保存；没有主观题时，自评循环直接跳过。
        printScoreWithSelfAssessment(scanner, out, paper, submission, score, resultRepository);

    }
    private static void printScoreWithSelfAssessment(
            Scanner scanner,
            PrintStream out,
            Paper paper,
            Submission submission,
            GradingService.ObjectiveScore objectiveScore,
            JsonGradingResultRepository resultRepository
    ) {
        double subjectiveEarned = 0.0;
        double subjectiveMax = 0.0;
        // 从客观题评分结果开始，逐道合并用户确认的主观题分数。
        Map<Integer, Double> scoresByQuestionNumber =
                new LinkedHashMap<>(objectiveScore.scoresByQuestionNumber());
        for (PaperQuestion question : paper.questions()) {
            if (question.type() != QuestionType.SUBJECTIVE_ITEM) {
                continue;
            }

            int number = question.questionNumber();
            String answer = submission.answersByQuestionNumber().get(number);

            out.printf("%n第 %d 题　%s%n", number, question.stem());
            out.println("你的作答：" + (answer.isBlank() ? "未作答" : answer));
            out.println("参考答案：" + question.answer());

            String explanation = question.explanation();
            if (explanation != null && !explanation.isBlank()) {
                out.println("解析：" + explanation);
            }

            var selfScore = readSelfScore(scanner, out, question.score());
            if (selfScore.isEmpty()) {
                out.println("已结束自评，本次成绩未保存");
                return;
            }

            double earned = selfScore.getAsDouble();
            scoresByQuestionNumber.put(number, earned);
            subjectiveEarned += earned;
            subjectiveMax += question.score();
        }

        if (objectiveScore.pendingSubjectiveCount() > 0) {
            out.printf("主观题得分 %.2f / %.2f%n", subjectiveEarned, subjectiveMax);
        }
        // 用户输入 y 后，汇总分和逐题明细会一起写入同一个成绩文件。
        GradingResult result = new GradingResult(
                paper.paperId(),
                objectiveScore.earnedScore(),
                objectiveScore.maxScore(),
                subjectiveEarned,
                subjectiveMax,
                scoresByQuestionNumber
        );
        out.printf("本次总分 %.2f / %.2f%n", result.totalEarned(), result.totalMax());
        out.println("输入 y 保存为正式成绩，其他输入返回菜单");

        if (!scanner.hasNextLine() || !scanner.nextLine().strip().equalsIgnoreCase("y")) {
            return;
        }

        try {
            resultRepository.insert(result);
            out.println("正式成绩已保存");
            printKnowledgeScores(out, paper, result);
        } catch (java.nio.file.FileAlreadyExistsException e) {
            out.println("这份试卷已有正式成绩，已保留原成绩");
        } catch (IOException e) {
            throw new UncheckedIOException("保存正式成绩失败", e);
        }
    }

    private static java.util.OptionalDouble readSelfScore(
            Scanner scanner, PrintStream out, double maxScore
    ) {
        while (true) {
            out.printf("请输入自评分（0 至 %s），直接回车结束自评%n", maxScore);
            if (!scanner.hasNextLine()) {
                return java.util.OptionalDouble.empty();
            }

            String input = scanner.nextLine().strip();
            if (input.isEmpty()) {
                return java.util.OptionalDouble.empty();
            }

            try {
                double score = Double.parseDouble(input);
                if (Double.isFinite(score) && score >= 0.0 && score <= maxScore) {
                    return java.util.OptionalDouble.of(score);
                }
            } catch (NumberFormatException e) {
                // 输入无效时，和超出范围的分数使用同一条提示。
            }

            out.println("分值无效，请重新输入");
        }
    }
    private static void printProfile(PrintStream out, Workspace workspace,
                                     PaperService service, KnowledgeRepository knowledge) {
        out.println("当前账户：" + workspace.username());
        var weakness = loadPracticeHistory(service, workspace).weakness();
        if (weakness.isEmpty()) {
            out.println("暂无薄弱知识点统计，保存正式成绩后可查看");
            return;
        }
        out.println("知识点薄弱程度（0～10，数值越高越薄弱）");
        // 组卷和个人主页读取同一份历史，界面展示的数值就是用于抽题的数值。
        weakness.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> {
                    String label = knowledge.findById(entry.getKey())
                            .map(point -> point.getSubject() + " / " + point.getChapter() + " / " + point.getName())
                            .orElse("知识点 " + entry.getKey());
                    out.printf("%s  %.2f%n", label, entry.getValue());
                });
    }

    private static void printObjectiveReview(PrintStream out, Paper paper,
                                             Map<Integer, String> answers, Map<Integer, Double> scores) {
        for (PaperQuestion question : paper.questions()) {
            int number = question.questionNumber();
            if (question.type() == QuestionType.SUBJECTIVE_ITEM || !scores.containsKey(number)) {
                continue;
            }
            out.printf("第 %d 题 %s（%.2f / %.2f）%n", number, question.stem(), scores.get(number),
                    question.score());
            String submitted = answers.get(number);
            if (submitted != null) {
                out.println("你的作答：" + (submitted.isBlank() ? "未作答" : submitted));
            }
            // 显示试卷快照中的答案和解析，保证题库后续更改不会改变评分依据。
            out.println("参考答案：" + question.answer());
            if (question.explanation() != null && !question.explanation().isBlank()) {
                out.println("解析：" + question.explanation());
            }
        }
    }

    private static void printKnowledgeScores(PrintStream out, Paper paper, GradingResult result) {
        // 重复查询只重新计算显示内容，不写入数据。
        var scores = new StatisticsService().summarizeByKnowledgePoint(paper, result);
        if (scores.isEmpty()) {
            out.println("这份历史成绩没有逐题明细");
            return;
        }

        scores.forEach((knowledgePointId, score) -> out.printf(
                "知识点 %d：%.2f / %.2f（%.1f%%）%n",
                knowledgePointId, score.earned(), score.max(), score.rate() * 100.0
        ));
    }
}
