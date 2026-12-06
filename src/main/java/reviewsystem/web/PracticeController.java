
package reviewsystem.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reviewsystem.domain.model.*;
import reviewsystem.infrastructure.file.PaperFileWriter;
import reviewsystem.infrastructure.migration.JsonToMysql;
import reviewsystem.service.PracticeApplicationService;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

@RestController
@RequestMapping("/api")
class PracticeController {
    private final PracticeApplicationService practice;
    private final PaperFileWriter text = new PaperFileWriter();

    PracticeController(PracticeApplicationService practice) {
        this.practice = practice;
    }

    @GetMapping("/practice-settings")
    PracticeSettings settings(HttpServletRequest request) {
        return practice.settings(SessionAccess.require(request).owner);
    }

    @PutMapping("/practice-settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void settings(@Valid @RequestBody SettingsInput input, HttpServletRequest request) {
        practice.saveSettings(SessionAccess.require(request).owner, new PracticeSettings(input.choice(),
                input.fillBlank(), input.subjective(), input.reviewPercent(), input.subjects(), input.rotate()));
    }

    @PostMapping("/paper-previews")
    PreviewView preview(@Valid @RequestBody PreviewInput input, HttpServletRequest request) {
        var state = SessionAccess.require(request);
        synchronized (state) {
            var preview = practice.preview(state.owner, input.type(), input.count());
            // 预览由服务器保存。客户端确认时只能提交令牌，不能替换抽中的题目 ID。
            state.token = UUID.randomUUID();
            state.preview = preview;
            return new PreviewView(state.token, preview.subjects(), preview.selections().stream()
                    .map(selection -> new SelectionView(selection.type(), selection.requestedCount(),
                            selection.actualCount(), selection.selectedQuestionIds())).toList());
        }
    }

    @PostMapping("/papers")
    @ResponseStatus(HttpStatus.CREATED)
    PaperView confirm(@Valid @RequestBody ConfirmInput input, HttpServletRequest request) {
        var state = SessionAccess.require(request);
        synchronized (state) {
            if (!input.previewToken().equals(state.token)) {
                throw new PracticeApplicationService.Conflict("预览无效、已取消或已确认");
            }
            Paper paper = practice.confirm(state.owner, state.preview);
            state.token = null;
            state.preview = null;
            return PaperView.from(paper);
        }
    }

    @DeleteMapping("/paper-previews/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID token, HttpServletRequest request) {
        var state = SessionAccess.require(request);
        synchronized (state) {
            if (token.equals(state.token)) {
                state.token = null;
                state.preview = null;
            }
        }
    }

    @GetMapping("/papers/{id}")
    PaperView paper(@PathVariable @Positive int id, HttpServletRequest request) {
        return PaperView.from(practice.paper(SessionAccess.require(request).owner, id));
    }

    @GetMapping(value = "/papers/{id}/exports/{file}", produces = "text/plain;charset=UTF-8")
    ResponseEntity<String> export(@PathVariable @Positive int id, @PathVariable String file,
                                  HttpServletRequest request) {
        var paper = practice.paper(SessionAccess.require(request).owner, id);
        String content = switch (file) {
            case "paper.txt" -> text.renderPaper(paper);
            case "answer.txt" -> text.renderAnswer(paper);
            case "submission.txt" -> text.renderSubmission(paper);
            default -> throw new NoSuchElementException("导出格式不存在");
        };
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + file)
                .body(content);
    }

    @PostMapping("/papers/{id}/grading-preview")
    PracticeApplicationService.Review assess(@PathVariable @Positive int id, @Valid @RequestBody AnswersInput input,
                                             HttpServletRequest request) {
        return practice.assess(SessionAccess.require(request).owner, id, input.answers());
    }

    @PostMapping("/papers/{id}/result")
    GradingResult submit(@PathVariable @Positive int id, @Valid @RequestBody GradingInput input,
                         HttpServletRequest request) {
        return practice.submit(SessionAccess.require(request).owner, id, input.answers(), input.selfScores());
    }

    @GetMapping("/papers/{id}/result")
    PracticeApplicationService.Review result(@PathVariable @Positive int id, HttpServletRequest request) {
        return practice.result(SessionAccess.require(request).owner, id);
    }

    @GetMapping("/legacy/papers/{id}")
    PaperView legacyPaper(@PathVariable @Positive int id, HttpServletRequest request) {
        SessionAccess.require(request);
        return PaperView.from(practice.paper(JsonToMysql.LEGACY_OWNER, id));
    }

    @GetMapping("/legacy/papers/{id}/result")
    PracticeApplicationService.Review legacyResult(@PathVariable @Positive int id, HttpServletRequest request) {
        SessionAccess.require(request);
        return practice.result(JsonToMysql.LEGACY_OWNER, id);
    }

    record SettingsInput(@Min(0) @Max(500) int choice, @Min(0) @Max(500) int fillBlank,
                         @Min(0) @Max(500) int subjective, @Min(0) @Max(100) int reviewPercent,
                         @NotNull @Size(max = 64) List<@NotBlank @Size(max = 191) String> subjects,
                         boolean rotate) {}
    record PreviewInput(QuestionType type, @Min(1) @Max(500) Integer count) {}
    record ConfirmInput(@NotNull UUID previewToken) {}
    record SelectionView(QuestionType type, int requestedCount, int actualCount, List<Integer> questionIds) {}
    record PreviewView(UUID previewToken, List<String> subjects, List<SelectionView> selections) {}
    record AnswersInput(@NotNull @Size(max = 1500) Map<@Positive Integer, @NotNull @Size(max = 12000) String> answers) {}
    record GradingInput(@NotNull @Size(max = 1500) Map<@Positive Integer, @NotNull @Size(max = 12000) String> answers,
                        @NotNull @Size(max = 500) Map<@Positive Integer, @NotNull @PositiveOrZero Double> selfScores) {}
    record QuestionView(int number, QuestionType type, String stem, Map<String, String> options, double score) {}
    record PaperView(int paperId, List<QuestionView> questions) {
        static PaperView from(Paper paper) {
            return new PaperView(paper.paperId(), paper.questions().stream()
                    .map(q -> new QuestionView(q.questionNumber(), q.type(), q.stem(), q.options(), q.score()))
                    .toList());
        }
    }
}
