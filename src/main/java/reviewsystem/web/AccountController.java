
package reviewsystem.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reviewsystem.infrastructure.mybatis.MyBatisWorkspaceStore;
import reviewsystem.service.LocalAccountService;
import reviewsystem.service.PracticeApplicationService;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api")
class AccountController {
    private final MyBatisWorkspaceStore store;
    private final PracticeApplicationService practice;

    AccountController(MyBatisWorkspaceStore store, PracticeApplicationService practice) {
        this.store = store;
        this.practice = practice;
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    Account register(@Valid @RequestBody Credentials input) {
        String owner = LocalAccountService.normalizeUsername(input.username());
        char[] password = input.password().toCharArray();
        try {
            store.createAccount(owner, LocalAccountService.encodePassword(password));
            return new Account(owner);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    @PostMapping("/session")
    Account login(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        String owner = LocalAccountService.normalizeUsername(input.username());
        char[] password = input.password().toCharArray();
        try {
            if (store.credential(owner).filter(value -> LocalAccountService.matchesPassword(password, value)).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
            }
        } finally {
            Arrays.fill(password, '\0');
        }
        var old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        request.getSession().setAttribute(SessionAccess.KEY, new SessionState(owner));
        return new Account(owner);
    }

    @DeleteMapping("/session")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @GetMapping("/me")
    Profile profile(HttpServletRequest request) {
        String owner = SessionAccess.require(request).owner;
        return new Profile(owner, practice.profile(owner));
    }

    record Credentials(@NotBlank @Size(max = 64) String username,
                       @NotNull @Size(min = 8, max = 128) String password) {}
    record Account(String username) {}
    record Profile(String username, List<PracticeApplicationService.Weakness> weakness) {}
}
