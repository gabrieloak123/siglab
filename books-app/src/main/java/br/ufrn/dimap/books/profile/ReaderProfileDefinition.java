package br.ufrn.dimap.books.profile;

import br.ufrn.dimap.siglab.framework.profile.MembershipSnapshot;
import br.ufrn.dimap.siglab.framework.profile.ProfileAttribute;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.framework.profile.UserProfileDefinition;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
@Transactional(readOnly = true)
class ReaderProfileDefinition implements UserProfileDefinition {
    private static final String MEMBER = "MEMBER";
    private static final String LEADER = "LEADER";
    private static final String MEMBERS = """
            SELECT reader_id, group_id, is_leader FROM book_group_members
            """;
    private final ReaderProfileRepository repository;
    private final JdbcClient jdbc;

    ReaderProfileDefinition(ReaderProfileRepository repository, JdbcClient jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Override
    public String key() {
        return "reader";
    }

    @Override
    public List<ProfileAttribute> attributes() {
        return List.of(
                new ProfileAttribute("favoriteBookIds", "Livros favoritos", ProfileAttribute.Kind.NUMBER_LIST, false, 0),
                new ProfileAttribute("favoriteAuthorIds", "Autores favoritos", ProfileAttribute.Kind.NUMBER_LIST, false, 0),
                new ProfileAttribute("favoriteGenres", "Gêneros favoritos", ProfileAttribute.Kind.TEXT_LIST, false, 0));
    }

    @Override
    public Set<String> roles() {
        return Set.of(MEMBER, LEADER);
    }

    @Override
    public Optional<ProfileSnapshot> read(Long userId) {
        return repository.findFavorites(userId).map(favorites -> new ProfileSnapshot(userId, Map.of(
                "favoriteBookIds", favorites.bookIds(),
                "favoriteAuthorIds", favorites.authorIds(),
                "favoriteGenres", favorites.genres())));
    }

    @Override
    @Transactional
    public ProfileSnapshot writeFromAccount(Long userId, Map<String, Object> values) {
        return write(userId, values);
    }

    @Override
    @Transactional
    public ProfileSnapshot write(Long userId, Map<String, Object> values) {
        ReaderFavoriteChanges changes = ReaderFavoriteChanges.parse(values);
        repository.lockAccount(userId);
        changes.bookIds().ifPresent(ids -> repository.replaceFavoriteBooks(userId, ids));
        changes.authorIds().ifPresent(ids -> repository.replaceFavoriteAuthors(userId, ids));
        changes.genres().ifPresent(genres -> repository.replaceFavoriteGenres(userId, genres));
        return read(userId).orElseThrow();
    }

    @Override
    public List<MembershipSnapshot> membershipsOf(Long userId) {
        return memberships(MEMBERS + " WHERE reader_id = :id ORDER BY group_id", Map.of("id", userId)).list();
    }

    @Override
    public List<MembershipSnapshot> membersOf(String scopeId) {
        return memberships(MEMBERS + " WHERE group_id = :group ORDER BY reader_id", Map.of("group", scopeId)).list();
    }

    @Override
    public Optional<MembershipSnapshot> membership(Long userId, String scopeId) {
        return memberships(MEMBERS + " WHERE reader_id = :id AND group_id = :group",
                Map.of("id", userId, "group", scopeId)).optional();
    }

    @Override
    @Transactional
    public MembershipSnapshot join(Long userId, String scopeId, Set<String> roles) {
        boolean leader = leaderRole(roles);
        repository.lockAccount(userId);
        lockGroup(scopeId);
        int inserted = jdbc.sql("""
                INSERT INTO book_group_members (reader_id, group_id, is_leader)
                VALUES (:id, :group, :leader)
                ON CONFLICT (group_id, reader_id) DO NOTHING
                """).params(Map.of("id", userId, "group", scopeId, "leader", leader)).update();
        if (inserted == 0) {
            throw new IllegalStateException("O leitor já pertence ao grupo.");
        }
        return snapshot(userId, scopeId, leader);
    }

    @Override
    @Transactional
    public MembershipSnapshot changeRoles(Long userId, String scopeId, Set<String> roles) {
        boolean leader = leaderRole(roles);
        lockGroup(scopeId);
        MembershipSnapshot current = requireMembership(userId, scopeId);
        if (!leader) {
            requireAnotherLeader(current);
        }
        jdbc.sql("""
                UPDATE book_group_members SET is_leader = :leader
                WHERE reader_id = :id AND group_id = :group
                """).params(Map.of("id", userId, "group", scopeId, "leader", leader)).update();
        return snapshot(userId, scopeId, leader);
    }

    @Override
    @Transactional
    public void leave(Long userId, String scopeId) {
        lockGroup(scopeId);
        requireAnotherLeader(requireMembership(userId, scopeId));
        jdbc.sql("DELETE FROM book_group_members WHERE reader_id = :id AND group_id = :group")
                .params(Map.of("id", userId, "group", scopeId)).update();
    }

    @Override
    @Transactional
    public void beforeUserDeleted(Long userId) {
        repository.lockAccount(userId);
        for (MembershipSnapshot member : membershipsOf(userId)) {
            lockGroup(member.scopeId());
            membership(userId, member.scopeId()).ifPresent(this::requireAnotherLeader);
        }
    }

    private JdbcClient.MappedQuerySpec<MembershipSnapshot> memberships(String sql, Map<String, ?> parameters) {
        return jdbc.sql(sql).params(parameters).query((row, index) ->
                snapshot(row.getLong("reader_id"), row.getString("group_id"), row.getBoolean("is_leader")));
    }

    private static MembershipSnapshot snapshot(Long userId, String scopeId, boolean leader) {
        return new MembershipSnapshot(userId, scopeId, leader ? Set.of(MEMBER, LEADER) : Set.of(MEMBER), Map.of());
    }

    private MembershipSnapshot requireMembership(Long userId, String scopeId) {
        return membership(userId, scopeId)
                .orElseThrow(() -> new IllegalArgumentException("Vínculo de grupo não encontrado."));
    }

    private boolean leaderRole(Set<String> roles) {
        if (roles == null || roles.isEmpty() || !roles().containsAll(roles)) {
            throw new IllegalArgumentException("Papéis inválidos para o grupo.");
        }
        return roles.contains(LEADER);
    }

    private void lockGroup(String scopeId) {
        jdbc.sql("SELECT id FROM book_groups WHERE id = :group FOR UPDATE")
                .param("group", scopeId).query(String.class).optional()
                .orElseThrow(() -> new IllegalArgumentException("Grupo não encontrado."));
    }

    private void requireAnotherLeader(MembershipSnapshot member) {
        if (member.hasRole(LEADER) && countWithRole(member.scopeId(), LEADER) <= 1) {
            throw new LastLeaderException();
        }
    }

    static final class LastLeaderException extends IllegalStateException {
        LastLeaderException() {
            super("O grupo deve manter pelo menos um líder.");
        }
    }
}
