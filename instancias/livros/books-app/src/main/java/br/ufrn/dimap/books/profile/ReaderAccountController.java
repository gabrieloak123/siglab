package br.ufrn.dimap.books.profile;

import br.ufrn.dimap.books.profile.ReaderAccountService.AccountView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class ReaderAccountController {
    private final ReaderAccountService service;

    public ReaderAccountController(ReaderAccountService service) {
        this.service = service;
    }

    @PostMapping(consumes = "application/json")
    public ResponseEntity<AccountView> create(@Valid @RequestBody AccountCreate request) {
        AccountView account = service.create(request.name(), request.email(), request.password(), request.profile());
        return ResponseEntity.created(URI.create("/api/account")).body(account);
    }

    @GetMapping
    public AccountView read(Principal principal) {
        return service.read(principal.getName());
    }

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @PatchMapping(consumes = "application/json")
    public AccountView update(Principal principal, @Valid @RequestBody AccountPatch patch) {
        return service.update(principal.getName(), patch.name(), patch.email(), patch.profile());
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(Principal principal) {
        service.delete(principal.getName());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalidProfile(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, String>> duplicateEmail() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "E-mail já cadastrado."));
    }

    @ExceptionHandler(ReaderProfileDefinition.LastLeaderException.class)
    ResponseEntity<Map<String, String>> lastLeader(ReaderProfileDefinition.LastLeaderException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> dependentRecords() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "A operação conflita com registros vinculados à conta."));
    }

    public record AccountPatch(String name, @Email String email, Map<String, Object> profile) {}

    public record AccountCreate(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            Map<String, Object> profile) {}
}
