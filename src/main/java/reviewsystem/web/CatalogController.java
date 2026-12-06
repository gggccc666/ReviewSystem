
package reviewsystem.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reviewsystem.domain.model.*;
import reviewsystem.repository.QuestionRepository;
import reviewsystem.service.KnowledgeService;
import reviewsystem.service.QuestionService;
import reviewsystem.service.QuestionBankApplicationService;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api")
class CatalogController {
    private final KnowledgeService knowledge;
    private final QuestionService questions;
    private final QuestionRepository bank;
    private final QuestionBankApplicationService edits;

    CatalogController(KnowledgeService knowledge, QuestionService questions, QuestionRepository bank,
                      QuestionBankApplicationService edits) {
        this.knowledge = knowledge;
        this.questions = questions;
        this.bank = bank;
        this.edits = edits;
    }

    @GetMapping("/knowledge-points")
    List<KnowledgePoint> knowledge(@RequestParam @NotBlank @Size(max = 191) String subject,
                                   @RequestParam(required = false) @Size(max = 191) String chapter,
                                   HttpServletRequest request) {
        SessionAccess.require(request);
        return knowledge.findBySubject(subject).stream()
                .filter(point -> chapter == null || chapter.isBlank() || point.getChapter().equals(chapter)).toList();
    }

    @GetMapping("/knowledge-points/{id}")
    KnowledgePoint knowledgeById(@PathVariable @Positive int id, HttpServletRequest request) {
        SessionAccess.require(request);
        return knowledge.getById(id).orElseThrow(() -> new NoSuchElementException("知识点不存在"));
    }

    @GetMapping("/questions")
    List<Question> questions(HttpServletRequest request) {
        SessionAccess.require(request);
        return bank.findAll();
    }

    @GetMapping("/questions/{id}")
    Question question(@PathVariable @Positive int id, HttpServletRequest request) {
        SessionAccess.require(request);
        return requireQuestion(id);
    }

    @PostMapping("/questions")
    @ResponseStatus(HttpStatus.CREATED)
    Question create(@Valid @RequestBody QuestionInput input, HttpServletRequest request) {
        SessionAccess.require(request);
        var question = toQuestion(input, true);
        questions.addQuestion(question);
        return question;
    }

    @PutMapping("/questions/{id}")
    Question update(@PathVariable @Positive int id, @Valid @RequestBody QuestionInput input, HttpServletRequest request) {
        SessionAccess.require(request);
        if (id != input.id()) {
            throw new IllegalArgumentException("路径与正文的题目 ID 不一致");
        }
        return edits.update(toQuestion(input, true));
    }

    @DeleteMapping("/questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable @Positive int id, HttpServletRequest request) {
        SessionAccess.require(request);
        edits.deactivate(id);
    }

    private Question requireQuestion(int id) {
        return questions.getById(id).orElseThrow(() -> new NoSuchElementException("题目不存在"));
    }

    private Question toQuestion(QuestionInput input, boolean active) {
        if (knowledge.getById(input.knowledgePointId()).isEmpty()) {
            throw new IllegalArgumentException("题目引用的知识点不存在");
        }
        if (input.type() == QuestionType.CHOICE) {
            if (input.options() == null || input.options().size() < 2) {
                throw new IllegalArgumentException("选择题至少需要两个选项");
            }
            return Question.createChoice(input.id(), input.knowledgePointId(), input.stem(), input.answer(),
                    input.explanation(), input.directKnowledge(), active, input.defaultScore(), input.options());
        }
        return Question.createWithoutChoice(input.id(), input.knowledgePointId(), input.type(), input.stem(),
                input.answer(), input.explanation(), input.directKnowledge(), active, input.defaultScore());
    }

    record QuestionInput(@Positive int id, @Positive int knowledgePointId, @NotNull QuestionType type,
                         @NotBlank @Size(max = 12000) String stem, @NotBlank @Size(max = 12000) String answer,
                         @Size(max = 12000) String explanation, boolean directKnowledge,
                         @Positive double defaultScore, @Size(max = 26) Map<@Pattern(regexp = "[A-Z]") String,
                         @NotBlank @Size(max = 12000) String> options) {}
}
