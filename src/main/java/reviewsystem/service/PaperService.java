package reviewsystem.service;

import reviewsystem.domain.model.*;
import reviewsystem.domain.model.strategy.RouletteWeightedSelectionStrategy;
import reviewsystem.domain.model.strategy.WeightedSelectionStrategy;
import reviewsystem.repository.KnowledgeRepository;
import reviewsystem.repository.PaperRepository;

import java.util.*;

public class PaperService {
    private final QuestionService questionService;
    private final QuestionWeightCalculator weightCalculator;
    private final KnowledgeRepository knowledgeRepository;
    private final WeightedSelectionStrategy selectionStrategy;
    private final IdGenerator idGenerator;
    private final PaperRepository paperRepository;
    
    public PaperService(
            QuestionService questionService,
            KnowledgeRepository knowledgeRepository,
            QuestionWeightCalculator weightCalculator,
            WeightedSelectionStrategy selectionStrategy,
            IdGenerator idGenerator,
            PaperRepository paperRepository){
        this.questionService=questionService;
        this.knowledgeRepository=knowledgeRepository;
        this.selectionStrategy=selectionStrategy;
        this.weightCalculator=weightCalculator;
        this.idGenerator=idGenerator;
        this.paperRepository=paperRepository;
    }

    public PaperGenerationPreview preview(QuestionType type,
                                          int requestedCount,
                                          Map<Integer,Double> weaknessByKnowledgePointId){

        if (requestedCount <= 0) {
            throw new IllegalArgumentException("预览题量必须大于 0");
        }

        List<Question> candidates = questionService.findActiveByType(type);
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("没有符合题型的可用题目：" + type);
        }

        int actualCount = Math.min(requestedCount, candidates.size());
        Map<Integer, Double> weights = weightCalculator.calculate(
                candidates, knowledgeRepository, weaknessByKnowledgePointId);

        List<Integer> finalQuestions= selectionStrategy.select(candidates, weights, actualCount);

        return new PaperGenerationPreview(type,requestedCount,finalQuestions);
    }

    public PaperGenerationPreview preview(QuestionType type, int requestedCount, List<String> subjects,
                                          int reviewPercent, Set<Integer> mistakes,
                                          Map<Integer, Double> weakness) {
        if (requestedCount <= 0 || reviewPercent < 0 || reviewPercent > 100) {
            throw new IllegalArgumentException("题量或错题比例无效");
        }
        List<Question> candidates = questionService.findActiveByType(type);
        List<List<Question>> groups = subjects.isEmpty()
                ? List.of(candidates)
                : subjects.stream().map(subject -> candidates.stream()
                        .filter(question -> knowledgeRepository.findById(question.getKnowledgePointId())
                                .filter(point -> point.getSubject().equals(subject)).isPresent())
                        .toList()).toList();

        // 按科目轮流分配题额，跳过题额已经用完的科目。这样题库允许时各科题量接近。
        int[] counts = new int[groups.size()];
        long available = groups.stream().mapToLong(List::size).sum();
        int remaining = (int) Math.min(requestedCount, available);
        while (remaining > 0) {
            for (int i = 0; i < counts.length && remaining > 0; i++) {
                if (counts[i] < groups.get(i).size()) {
                    counts[i]++;
                    remaining--;
                }
            }
        }

        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0) {
                selectPracticeQuestions(groups.get(i), counts[i], reviewPercent, mistakes, weakness, selected);
            }
        }
        return new PaperGenerationPreview(type, requestedCount, selected);
    }

    private void selectPracticeQuestions(List<Question> candidates, int count, int reviewPercent,
                                         Set<Integer> mistakes, Map<Integer, Double> weakness,
                                         List<Integer> selected) {
        var review = candidates.stream().filter(q -> mistakes.contains(q.getId())).toList();
        var regular = candidates.stream().filter(q -> !mistakes.contains(q.getId())).toList();
        int target = (int) Math.round(count * reviewPercent / 100.0);
        // 任一类题目不足时，用另一类补齐，同一道题始终只从一个集合抽取。
        int reviewCount = Math.min(review.size(), Math.max(target, count - regular.size()));
        var weights = weightCalculator.calculate(candidates, knowledgeRepository, weakness);
        selected.addAll(selectionStrategy.select(review, weights, reviewCount));
        selected.addAll(selectionStrategy.select(regular, weights, count - reviewCount));
    }

    public Paper confirmGeneration(PaperGenerationPreview preview) {
        return confirmGeneration(List.of(preview));
    }

    public Paper confirmGeneration(List<PaperGenerationPreview> previews) {
        List<PaperQuestion> paperQuestions = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (var preview : previews) {
            for (int id : preview.selectedQuestionIds()) {
                Question question = questionService.getById(id).orElseThrow(
                        () -> new IllegalArgumentException("未找到题目 " + id + "，请重新预览"));
                if (!question.getActive() || question.getType() != preview.type()) {
                    throw new IllegalArgumentException("题目 " + id + " 已变化，请重新预览");
                }
                if (!ids.add(id)) {
                    throw new IllegalArgumentException("试卷中题目重复：" + id);
                }
                // 所有题型共用一套连续题号，答案和答题卡依靠这个题号对应。
                paperQuestions.add(new PaperQuestion(paperQuestions.size() + 1, id,
                        question.getKnowledgePointId(), question.getType(), question.getStem(),
                        question.getOptions(), question.getAnswer(), question.getExplanation(),
                        question.getDefaultScore()));
            }
        }
        Paper paper = new Paper(idGenerator.nextPaperId(), paperQuestions);
        paperRepository.insert(paper);
        return paper;
    }

    public Optional<Paper> getById(int paperId){
        return paperRepository.findById(paperId);
    }
}
