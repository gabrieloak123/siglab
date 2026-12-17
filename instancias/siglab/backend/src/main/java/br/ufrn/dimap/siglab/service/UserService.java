package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;
import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.dto.UpdateUserRequest;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final IndexingQueue indexing;
    private final TransactionTemplate transaction;
    private final UserProfileRegistry profiles;
    private final AccountProfile accountProfile;
    private final ApplicationEventPublisher events;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, IndexingQueue indexing,
                       TransactionTemplate transaction, UserProfileRegistry profiles, AccountProfile accountProfile,
                       ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.indexing = indexing;
        this.transaction = transaction;
        this.profiles = profiles;
        this.accountProfile = accountProfile;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<User> findAll() { return userRepository.findAll(); }

    @Transactional(readOnly = true)
    public Optional<User> findById(Long id) { return userRepository.findById(id); }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) { return userRepository.findByEmail(email); }

    @Transactional
    public User save(User user) {
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            String trimmedEmail = user.getEmail().trim();
            user.setEmail(trimmedEmail);
            if (userRepository.existsByEmailIgnoreCase(trimmedEmail)) {
                throw new ConflictException("Já existe um usuário cadastrado com esse e-mail.");
            }
        }
        if (user.getPassword() != null && !user.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        User saved = userRepository.save(user);
        indexing.enqueue("USER", saved.getId().toString());
        return saved;
    }

    public User update(Long id, UpdateUserRequest userDetails) {
        if (userDetails.name() == null || userDetails.name().isBlank()
                || userDetails.email() == null || userDetails.email().isBlank())
            throw new IllegalArgumentException("Nome e e-mail são obrigatórios.");

        return transaction.execute(status -> {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + id));
            user.setName(userDetails.name().trim());
            String email = userDetails.email().trim();
            userRepository.findByEmailIgnoreCase(email).filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> { throw new ConflictException("E-mail já cadastrado."); });
            user.setEmail(email);
            if (userDetails.password() != null && !userDetails.password().isBlank()) {
                user.setPassword(passwordEncoder.encode(userDetails.password()));
            }
            User saved = userRepository.save(user);

            accountProfile.update(id, userDetails.profile());
            events.publishEvent(new RecommendationChange(PROFILE_CHANGED, id.toString(), id));

            indexing.enqueue("USER", saved.getId().toString());
            return saved;
        });
    }

    @Transactional
    public void deleteById(Long id, String password) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + id));

        if (password == null || password.isBlank()) {
            throw new AccessDeniedException("A confirmação da senha é obrigatória para excluir a conta de usuário.");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new AccessDeniedException("Senha incorreta. Não foi possível excluir a conta.");
        }

        profiles.all().forEach(profile -> profile.beforeUserDeleted(id));
        userRepository.deleteById(id);
        events.publishEvent(new RecommendationChange(PROFILE_DELETED, id.toString(), id));
    }
}
