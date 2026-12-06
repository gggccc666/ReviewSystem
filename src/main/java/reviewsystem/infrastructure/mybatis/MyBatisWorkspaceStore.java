
package reviewsystem.infrastructure.mybatis;

import reviewsystem.domain.model.GradingResult;
import reviewsystem.domain.model.PracticeSettings;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

public final class MyBatisWorkspaceStore {
    private final ReviewMapper mapper;

    public MyBatisWorkspaceStore(ReviewMapper mapper) {
        this.mapper = mapper;
    }

    public Optional<String> credential(String owner) {
        return Optional.ofNullable(mapper.accountCredential(owner));
    }

    public void createAccount(String owner, String credential) {
        mapper.insertAccount(owner, credential);
    }

    public long nextPaperId(String owner) {
        return (long) mapper.maxPaperId(owner) + 1;
    }

    public boolean lockAccount(String owner) {
        return mapper.lockAccount(owner) != null;
    }

    public boolean lockPaper(String owner, int paperId) {
        return mapper.lockPaper(owner, paperId) != null;
    }

    public List<Integer> gradedIds(String owner) {
        return mapper.gradedIds(owner);
    }

    public Optional<GradingResult> result(String owner, int paperId) {
        var row = mapper.result(owner, paperId);
        if (row == null) {
            return Optional.empty();
        }
        var scores = new LinkedHashMap<Integer, Double>();
        mapper.scores(owner, paperId).forEach(score -> scores.put(score.number(), score.earned()));
        return Optional.of(new GradingResult(row.paperId(), row.objectiveEarned(), row.objectiveMax(),
                row.subjectiveEarned(), row.subjectiveMax(), scores, row.submittedAt()));
    }

    // 调用方必须在同一事务内保存总分和明细。
    public void saveResult(String owner, GradingResult result) {
        mapper.insertResult(owner, result);
        result.scoresByQuestionNumber().forEach((number, earned) ->
                mapper.insertScore(owner, result.paperId(), number, earned));
    }

    public PracticeSettings settings(String owner) {
        var row = mapper.settings(owner);
        return row == null ? PracticeSettings.defaults() : new PracticeSettings(row.choice(), row.fillBlank(),
                row.subjective(), row.reviewPercent(), JsonColumns.subjects(row.subjects()), row.rotate());
    }

    public void saveSettings(String owner, PracticeSettings settings) {
        mapper.saveSettings(owner, new ReviewMapper.SettingsRow(settings.choice(), settings.fillBlank(),
                settings.subjective(), settings.reviewPercent(), JsonColumns.write(settings.subjects()),
                settings.rotate()));
    }
}
