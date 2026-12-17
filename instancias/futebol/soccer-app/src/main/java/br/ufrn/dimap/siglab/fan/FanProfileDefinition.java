package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;

import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.exception.GroupMustHaveLeaderException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.*;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.FanGroupRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Component
public class FanProfileDefinition implements UserProfileDefinition {

    public static final String KEY = "fan";
    public static final String ROLE_MEMBER = "MEMBER";
    public static final String ROLE_LEADER = "LEADER";

    private final UserRepository users;
    private final FanProfileRepository profiles;
    private final FanGroupRepository groups;
    private final FanMembershipRepository memberships;
    private final ApplicationEventPublisher events;

    public FanProfileDefinition(UserRepository users, FanProfileRepository profiles, FanGroupRepository groups,
                                FanMembershipRepository memberships, ApplicationEventPublisher events) {
        this.users = users;
        this.profiles = profiles;
        this.groups = groups;
        this.memberships = memberships;
        this.events = events;
    }

    @Override
    public String key() { return KEY; }

    @Override
    public List<ProfileAttribute> attributes() {
        return List.of(
                new ProfileAttribute("favorite_team", "Time do coração", ProfileAttribute.Kind.TEXT, true, 1),
                new ProfileAttribute("followed_teams", "Times que acompanha", ProfileAttribute.Kind.TEXT_LIST, false, 20),
                new ProfileAttribute("followed_leagues", "Ligas que acompanha", ProfileAttribute.Kind.TEXT_LIST, false, 20));
    }

    @Override
    public Set<String> roles() { return Set.of(ROLE_MEMBER, ROLE_LEADER); }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfileSnapshot> read(Long userId) {
        return profiles.findById(userId).map(this::snapshot);
    }

    @Override
    public List<String> publicTopics(Long userId) {
        return profiles.findById(userId).map(p -> {
            LinkedHashSet<String> topics = new LinkedHashSet<>();
            add(topics, p.getFavoriteTeam());
            if (p.getFollowedTeams() != null) for (String s : p.getFollowedTeams()) add(topics, s);
            if (p.getFollowedLeagues() != null) for (String s : p.getFollowedLeagues()) add(topics, s);
            return List.copyOf(topics);
        }).orElse(List.of());
    }

    @Override
    @Transactional
    public ProfileSnapshot writeFromAccount(Long userId, Map<String, Object> attributes) {
        return write(userId, attributes);
    }

    @Override
    @Transactional
    public ProfileSnapshot write(Long userId, Map<String, Object> values) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + userId));

        FanProfile profile = profiles.findById(userId).orElseGet(() -> {
            FanProfile created = new FanProfile();
            created.setUser(user);
            return created;
        });

        for (var entry : values.entrySet()) {
            switch (entry.getKey()) {
                case "favorite_team" -> profile.setFavoriteTeam(favoriteTeam(entry.getValue()));
                case "followed_teams" -> profile.setFollowedTeams(topics(entry.getKey(), entry.getValue()));
                case "followed_leagues" -> profile.setFollowedLeagues(topics(entry.getKey(), entry.getValue()));
                default -> throw new IllegalArgumentException("Atributo de perfil não editável: " + entry.getKey());
            }
        }
        if (profile.getFavoriteTeam() == null || profile.getFavoriteTeam().isBlank()) {
            throw new IllegalArgumentException("Informe o time do coração.");
        }
        ProfileSnapshot saved = snapshot(profiles.save(profile));
        events.publishEvent(new RecommendationChange(PROFILE_CHANGED, userId.toString(), userId));
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipSnapshot> membershipsOf(Long userId) {
        return memberships.findByIdUserId(userId).stream().map(this::snapshot).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipSnapshot> membersOf(String scopeId) {
        return memberships.findByIdGroupId(scopeId).stream().map(this::snapshot).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MembershipSnapshot> membership(Long userId, String scopeId) {
        return memberships.findById(new FanMembershipId(userId, scopeId)).map(this::snapshot);
    }

    @Override
    @Transactional
    public MembershipSnapshot join(Long userId, String scopeId, Set<String> roles) {
        validateRoles(roles);
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + userId));
        FanGroup group = groups.findById(scopeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + scopeId));
        FanMembershipId id = new FanMembershipId(userId, scopeId);
        if (memberships.existsById(id)) throw new ConflictException("Você já é integrante deste grupo.");
        MembershipSnapshot saved = snapshot(memberships.save(new FanMembership(user, group, roles.contains(ROLE_LEADER))));
        events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, scopeId, userId));
        return saved;
    }

    @Override
    @Transactional
    public MembershipSnapshot changeRoles(Long userId, String scopeId, Set<String> roles) {
        validateRoles(roles);
        FanMembership membership = memberships.findById(new FanMembershipId(userId, scopeId))
                .orElseThrow(() -> new ResourceNotFoundException("Vínculo não encontrado para usuário " + userId + " no grupo " + scopeId));
        boolean leader = roles.contains(ROLE_LEADER);
        if (membership.isLeader() && !leader) requireAnotherLeader(scopeId);
        membership.setLeader(leader);
        MembershipSnapshot saved = snapshot(memberships.save(membership));
        events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, scopeId, userId));
        return saved;
    }

    @Override
    @Transactional
    public void leave(Long userId, String scopeId) {
        FanMembership membership = memberships.findById(new FanMembershipId(userId, scopeId))
                .orElseThrow(() -> new ResourceNotFoundException("Vínculo não encontrado para usuário " + userId + " no grupo " + scopeId));
        if (membership.isLeader()) requireAnotherLeader(scopeId);
        memberships.delete(membership);
        events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, scopeId, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public void beforeUserDeleted(Long userId) {
        for (FanMembership membership : memberships.findByIdUserId(userId)) {
            if (!membership.isLeader()) continue;
            String groupId = membership.getFanGroup().getGroup_id();
            groups.findForUpdate(groupId);
            if (countLeaders(groupId) <= 1) {
                throw new GroupMustHaveLeaderException("Transfira a liderança do grupo " + groupId + " antes de excluir a conta.");
            }
        }
    }

    @Override
    public long countWithRole(String scopeId, String role) {
        if (ROLE_LEADER.equals(role)) return countLeaders(scopeId);
        if (ROLE_MEMBER.equals(role)) return memberships.findByIdGroupId(scopeId).size();
        return 0;
    }

    private long countLeaders(String scopeId) {
        return memberships.findByIdGroupId(scopeId).stream().filter(FanMembership::isLeader).count();
    }

    private void requireAnotherLeader(String scopeId) {
        if (countLeaders(scopeId) <= 1) throw new GroupMustHaveLeaderException("O grupo deve manter pelo menos um líder.");
    }

    private void validateRoles(Set<String> roles) {
        if (roles == null || roles.isEmpty() || !roles().containsAll(roles)) {
            throw new IllegalArgumentException("Papéis inválidos: " + roles);
        }
        if (!roles.contains(ROLE_MEMBER)) throw new IllegalArgumentException("Todo vínculo deve ter o papel MEMBER.");
    }

    private ProfileSnapshot snapshot(FanProfile profile) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("favorite_team", profile.getFavoriteTeam());
        values.put("followed_teams", profile.getFollowedTeams() == null ? new String[0] : profile.getFollowedTeams());
        values.put("followed_leagues", profile.getFollowedLeagues() == null ? new String[0] : profile.getFollowedLeagues());
        return new ProfileSnapshot(profile.getUserId(), values);
    }

    private MembershipSnapshot snapshot(FanMembership membership) {
        Map<String, Object> attrs = read(membership.getUser().getId()).map(ProfileSnapshot::attributes).orElseGet(Map::of);
        return new MembershipSnapshot(membership.getUser().getId(), membership.getFanGroup().getGroup_id(), membership.roles(), attrs);
    }

    private String[] topics(String field, Object value) {
        Collection<?> entries;
        if (value instanceof String[] array) {
            entries = Arrays.asList(array);
        } else if (value instanceof List<?> list) {
            entries = list;
        } else {
            throw new IllegalArgumentException(field + " deve ser uma lista de textos.");
        }

        Set<String> normalized = new LinkedHashSet<>();
        for (Object entry : entries) {
            if (!(entry instanceof String topic)) {
                throw new IllegalArgumentException(field + " deve conter apenas textos.");
            }
            add(normalized, topic);
        }
        if (normalized.size() > 20) {
            throw new IllegalArgumentException(field + " aceita até 20 tópicos distintos.");
        }
        return normalized.toArray(String[]::new);
    }

    private void add(Set<String> out, String value) { if (value != null && !value.isBlank()) out.add(value.trim()); }

    private String favoriteTeam(Object value) {
        if (!(value instanceof String team) || team.isBlank()) {
            throw new IllegalArgumentException("Informe o time do coração.");
        }
        String normalized = team.trim();
        if (normalized.codePointCount(0, normalized.length()) > 255) {
            throw new IllegalArgumentException("O time do coração deve ter até 255 caracteres.");
        }
        return normalized;
    }
}
