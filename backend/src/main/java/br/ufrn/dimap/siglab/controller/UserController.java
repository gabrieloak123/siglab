package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.AccountResponse;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.dto.UpdateUserRequest;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.research.ResearchUserResponse;
import br.ufrn.dimap.siglab.research.ResearchUserViewAssembler;
import br.ufrn.dimap.siglab.service.AuthService;
import br.ufrn.dimap.siglab.service.SessionUser;
import br.ufrn.dimap.siglab.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;
    private final SessionUser sessionUser;
    private final AuthService authService;
    private final ResearchUserViewAssembler researchUsers;
    private final AccountProfile accountProfile;

    public UserController(UserService userService, SessionUser sessionUser, AuthService authService,
                          ResearchUserViewAssembler researchUsers, AccountProfile accountProfile) {
        this.userService = userService;
        this.sessionUser = sessionUser;
        this.authService = authService;
        this.researchUsers = researchUsers;
        this.accountProfile = accountProfile;
    }

    @GetMapping
    public ResponseEntity<List<ResearchUserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.findAll().stream().map(researchUsers::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResearchUserResponse> getUserById(@PathVariable Long id) {
        return userService.findById(id)
                .map(researchUsers::toResponse)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + id));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createUser(@Valid @RequestBody RegistrationRequest request) {
        User createdUser = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(AccountResponse.from(createdUser, accountProfile));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccountResponse> updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest userDetails, HttpServletRequest request) {
        if (!sessionUser.require(request).getId().equals(id))
            throw new AccessDeniedException("Só é possível editar o próprio perfil.");
        User updatedUser = userService.update(id, userDetails);
        return ResponseEntity.ok(AccountResponse.from(updatedUser, accountProfile));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            HttpServletRequest request,
            @RequestParam(value = "password", required = false) String password) {
        if (!sessionUser.require(request).getId().equals(id))
            throw new AccessDeniedException("Só é possível excluir a própria conta.");
        userService.deleteById(id, password);
        return ResponseEntity.noContent().build();
    }
}
