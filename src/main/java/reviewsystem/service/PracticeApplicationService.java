
package reviewsystem.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import reviewsystem.domain.model.*;
import reviewsystem.infrastructure.mybatis.MyBatisWorkspaceStore;
import reviewsystem.repository.KnowledgeRepository;

import java.util.*;

@Service
public class PracticeApplicationService {
    private final AccountPaperServices papers;
    private final MyBatisWorkspaceStore store;
    private final KnowledgeRepository knowledge;
    private final GradingService grading;
    private final StatisticsService statistics;

    public PracticeApplicationService(AccountPaperServices papers, MyBatisWorkspaceStore store,
                                      KnowledgeRepository knowledge, GradingService grading,
                                      StatisticsService statistics) {
        this.papers = papers;
        this.store = store;
        this.knowledge = knowledge;
        this.grading = grading;
        this.statistics = statistics;
    }

    public PracticeSettings settings(String owner) {
        return store.settings(owner);
    }

    public void saveSettings(String owner, PracticeSettings settings) {
        for (String subject : settings.subjects()) {
            if (knowledge.findBySubject(subject).isEmpty()) {
                throw new IllegalArgumentException("未找到科目 " + subject);
            }
        }
        store.saveSettings(owner, settings);
    }

    @Transactional(readOnly = true)
    public Preview preview(String owner, QuestionType type, Integer count) {
        var service = papers.forOwner(owner);
        long nextId = store.nextPaperId(owner);
        var history = history(owner, service);
        if (type != null && count != null) {
            return new Preview(nextId, List.of(), List.of(service.preview(type, count, history.weakness())));
        }
        if (type != null || count != null) {
            throw new IllegalArgumentException("单题型预览需同时填写 type 和 count");
        }
        var settings = store.settings(owner);
        var subjects = settings.subjectsFor(nextId);
        List<PaperGenerationPreview> selections = new ArrayList<>();
        for (var kind : QuestionType.values()) {
            if (settings.count(kind) > 0) {
                selections.add(service.preview(kind, settings.count(kind), subjects, settings.reviewPercent(),
                        history.mistakes(), history.weakness()));
            }
        }
        return new Preview(nextId, subjects, selections);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Paper confirm(String owner, Preview preview) {
        if (preview.selections().stream().noneMatch(selection -> selection.actualCount() > 0)) {
            throw new IllegalArgumentException("预览没有可用题目");
        }
        // 同一账户先锁账户行，再读当前最大卷号。取消预览和事务回滚都不占用卷号。
        if (!store.lockAccount(owner)) {
            throw new NoSuchElementException("账户不存在");
        }
        if (store.nextPaperId(owner) != preview.nextPaperId()) {
            throw new Conflict("已有新试卷，请重新预览");
        }
        return papers.forOwner(owner).confirmGeneration(preview.selections());
    }

    public Paper paper(String owner, int id) {
        return papers.forOwner(owner).getById(id).orElseThrow(() -> new NoSuchElementException("试卷不存在"));
    }

    @Transactional(readOnly = true)
    public Review assess(String owner, int id, Map<Integer, String> answers) {
        var paper = paper(owner, id);
        var existing = store.result(owner, id);
        if (existing.isPresent()) {
            return review(paper, existing.get().scoresByQuestionNumber(), existing.get());
        }
        var objective = grade(paper, answers);
        return review(paper, objective.scoresByQuestionNumber(), null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradingResult submit(String owner, int id, Map<Integer, String> answers, Map<Integer, Double> selfScores) {
        if (!store.lockPaper(owner, id)) {
            throw new NoSuchElementException("试卷不存在");
        }
        // 两个请求同时提交时，后一个拿到行锁后会读到已保存的成绩。
        var existing = store.result(owner, id);
        if (existing.isPresent()) {
            return existing.get();
        }
        var paper = paper(owner, id);
        var objective = grade(paper, answers);
        Set<Integer> subjectiveNumbers = new HashSet<>();
        Map<Integer, Double> scores = new LinkedHashMap<>(objective.scoresByQuestionNumber());
        double earned = 0;
        double max = 0;
        for (PaperQuestion q : paper.questions()) {
            if (q.type() == QuestionType.SUBJECTIVE_ITEM) {
                int number = q.questionNumber();
                subjectiveNumbers.add(number);
                Double score = selfScores.get(number);
                if (score == null || !Double.isFinite(score) || score < 0 || score > q.score()) {
                    throw new IllegalArgumentException("第 " + number + " 题的自评分无效");
                }
                scores.put(number, score);
                earned += score;
                max += q.score();
            }
        }
        if (!subjectiveNumbers.equals(selfScores.keySet())) {
            throw new IllegalArgumentException("自评分题号必须与主观题完全对应");
        }
        var result = new GradingResult(id, objective.earnedScore(), objective.maxScore(), earned, max, scores);
        store.saveResult(owner, result);
        return result;
    }

    @Transactional(readOnly = true)
    public Review result(String owner, int id) {
        var paper = paper(owner, id);
        var result = store.result(owner, id).orElseThrow(() -> new NoSuchElementException("正式成绩不存在"));
        return review(paper, result.scoresByQuestionNumber(), result);
    }

    @Transactional(readOnly = true)
    public List<Weakness> profile(String owner) {
        return history(owner, papers.forOwner(owner)).weakness().entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new Weakness(entry.getKey(), knowledge.findById(entry.getKey()).orElse(null),
                        entry.getValue()))
                .toList();
    }

    private GradingService.ObjectiveScore grade(Paper paper, Map<Integer, String> answers) {
        Set<Integer> expected = new HashSet<>();
        paper.questions().forEach(q -> expected.add(q.questionNumber()));
        if (!expected.equals(answers.keySet()) || answers.values().stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("作答须包含全部卷内题号，可用空字符串表示未作答");
        }
        return grading.gradeObjectiveQuestions(paper, new Submission(paper.paperId(), answers));
    }

    private Review review(Paper paper, Map<Integer, Double> scores, GradingResult result) {
        var details = paper.questions().stream()
                .map(q -> new ReviewItem(q.questionNumber(), q.type(), q.stem(), q.answer(), q.explanation(),
                        q.score(), scores.get(q.questionNumber())))
                .toList();
        return new Review(details, result, result == null ? Map.of() : statistics.summarizeByKnowledgePoint(paper, result));
    }

    private History history(String owner, PaperService service) {
        Map<Integer, Double> weakness = new HashMap<>();
        Set<Integer> mistakes = new HashSet<>();
        for (int id : store.gradedIds(owner)) {
            var paper = service.getById(id).orElseThrow();
            var result = store.result(owner, id).orElseThrow();
            statistics.updateWeakness(weakness, paper, result);
            statistics.updateMistakes(mistakes, paper, result);
        }
        return new History(weakness, mistakes);
    }

    private record History(Map<Integer, Double> weakness, Set<Integer> mistakes) {}

    public record Preview(long nextPaperId, List<String> subjects, List<PaperGenerationPreview> selections) {
        public Preview {
            subjects = List.copyOf(subjects);
            selections = List.copyOf(selections);
        }
    }
    public record ReviewItem(int number, QuestionType type, String stem, String answer,
                             String explanation, double maxScore, Double earned) {}
    public record Review(List<ReviewItem> questions, GradingResult result,
                         Map<Integer, StatisticsService.KnowledgeScore> knowledgeScores) {}
    public record Weakness(int knowledgeId, KnowledgePoint point, double value) {}

    public static class Conflict extends RuntimeException {
        public Conflict(String message) {
            super(message);
        }
    }
}
