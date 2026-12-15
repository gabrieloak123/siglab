package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.exception.GroupMustHaveLeaderException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.*;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.ResearchGroupRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.service.InterestService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Component
@RequiredArgsConstructor
public class ResearchProfileDefinition implements UserProfileDefinition {

    public static final String KEY = "research";
    public static final String ROLE_MEMBER = "MEMBER";
    public static final String ROLE_LEADER = "LEADER";

    private final UserRepository users;
    private final ResearcherProfileRepository profiles;
    private final ResearchGroupRepository groups;
    private final ResearchMembershipRepository memberships;
    private final InterestService interests;

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public List<ProfileAttribute> attributes() {
        return List.of(
                new ProfileAttribute("interest_areas", "Áreas de interesse",
                        ProfileAttribute.Kind.TEXT_LIST, true, 3),
                new ProfileAttribute("authorId", "Google Scholar author_id",
                        ProfileAttribute.Kind.TEXT, false, 1),
                new ProfileAttribute("orcid", "ORCID",
                        ProfileAttribute.Kind.TEXT, false, 1));
    }

    @Override
    public Set<String> roles() {
        return Set.of(ROLE_MEMBER, ROLE_LEADER);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfileSnapshot> read(Long userId) {
        return profiles.findById(userId).map(this::snapshot);
    }

    @Override
    public List<String> publicTopics(Long userId) {
        return read(userId)
                .map(p -> p.attributes().get("interest_areas"))
                .filter(String[].class::isInstance)
                .map(String[].class::cast)
                .map(List::of)
                .orElse(List.of());
    }

    @Override
    @Transactional
    public ProfileSnapshot writeFromAccount(Long userId, Map<String, Object> attributes) {
        for (var entry : attributes.entrySet()) {
            Object value = entry.getValue();
            switch (entry.getKey()) {
                case "interest_areas" -> {
                    if (value != null && (!(value instanceof List<?> areas)
                            || !areas.stream().allMatch(String.class::isInstance))) {
                        throw new IllegalArgumentException("interest_areas deve ser uma lista de textos.");
                    }
                }
                case "authorId" -> {
                    if (value != null && (!(value instanceof String authorId) || authorId.trim().length() > 255)) {
                        throw new IllegalArgumentException("authorId deve ser um texto de até 255 caracteres.");
                    }
                }
                default -> throw new IllegalArgumentException("Atributo de perfil não editável: " + entry.getKey());
            }
        }
        return write(userId, attributes);
    }

    @Override
    @Transactional
    public ProfileSnapshot write(Long userId, Map<String, Object> values) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário não encontrado com o ID: " + userId));

        ResearcherProfile profile = profiles.findById(userId).orElseGet(() -> {
            ResearcherProfile created = new ResearcherProfile();
            created.setUser(user); // @MapsId derives userId from user
            return created;
        });

        if (values.containsKey("interest_areas")) {
            profile.setInterestAreas(interests.three(strings(values.get("interest_areas"))));
        }

        if (values.containsKey("authorId")) {
            String authorId = text(values.get("authorId"));
            if (authorId != null && !"ORCID".equals(user.getVerificationLevel())) {
                throw new AccessDeniedException("Vincule o ORCID antes de informar o author_id.");
            }
            if (authorId != null && profiles.existsByAuthorIdAndUserIdNot(authorId, userId)) {
                throw new ConflictException("author_id já cadastrado.");
            }
            profile.setAuthorId(authorId);
        }

        if (values.containsKey("orcid")) {
            String orcid = text(values.get("orcid"));
            if (orcid != null && profiles.existsByOrcidAndUserIdNot(orcid, userId)) {
                throw new ConflictException("ORCID já vinculado a outra conta.");
            }
            profile.setOrcid(orcid);
        }

        return snapshot(profiles.save(profile));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipSnapshot> membershipsOf(Long userId) {
        return memberships.findByUserId(userId).stream().map(this::snapshot).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MembershipSnapshot> membersOf(String scopeId) {
        return memberships.findByGroupId(scopeId).stream().map(this::snapshot).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MembershipSnapshot> membership(Long userId, String scopeId) {
        return memberships.findById(new ResearchMembershipId(userId, scopeId)).map(this::snapshot);
    }

    @Override
    @Transactional
    public MembershipSnapshot join(Long userId, String scopeId, Set<String> roles) {
        validateRoles(roles);
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o ID: " + userId));
        ResearchGroup group = groups.findById(scopeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + scopeId));

        ResearchMembershipId id = new ResearchMembershipId(userId, scopeId);
        if (memberships.existsById(id)) {
            throw new ConflictException("Você já é integrante deste grupo de pesquisa.");
        }

        ResearchMembership membership = new ResearchMembership(user, group, roles.contains(ROLE_LEADER));
        return snapshot(memberships.save(membership));
    }

    @Override
    @Transactional
    public MembershipSnapshot changeRoles(Long userId, String scopeId, Set<String> roles) {
        validateRoles(roles);
        ResearchMembership membership = memberships.findById(new ResearchMembershipId(userId, scopeId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Vínculo não encontrado para usuário " + userId + " no grupo " + scopeId));

        boolean leader = roles.contains(ROLE_LEADER);
        if (membership.isLeader() && !leader) {
            requireAnotherLeader(scopeId);
        }
        membership.setLeader(leader);
        return snapshot(memberships.save(membership));
    }

    @Override
    @Transactional
    public void leave(Long userId, String scopeId) {
        ResearchMembership membership = memberships.findById(new ResearchMembershipId(userId, scopeId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Vínculo não encontrado para usuário " + userId + " no grupo " + scopeId));
        if (membership.isLeader()) {
            requireAnotherLeader(scopeId);
        }
        memberships.delete(membership);
    }

    @Override
    @Transactional(readOnly = true)
    public void beforeUserDeleted(Long userId) {
        for (ResearchMembership membership : memberships.findByUserId(userId)) {
            if (!membership.isLeader()) continue;
            String groupId = membership.getResearchGroup().getGroup_id();
            groups.findForUpdate(groupId);
            if (countLeaders(groupId) <= 1) {
                throw new GroupMustHaveLeaderException(
                        "Transfira a liderança do grupo " + groupId + " antes de excluir a conta.");
            }
        }
    }

    @Override
    public long countWithRole(String scopeId, String role) {
        if (ROLE_LEADER.equals(role)) return countLeaders(scopeId);
        if (ROLE_MEMBER.equals(role)) return memberships.findByGroupId(scopeId).size();
        return 0;
    }

    private long countLeaders(String scopeId) {
        return memberships.findByGroupId(scopeId).stream().filter(ResearchMembership::isLeader).count();
    }

    private void requireAnotherLeader(String scopeId) {
        if (countLeaders(scopeId) <= 1) {
            throw new GroupMustHaveLeaderException("O grupo deve manter pelo menos um líder.");
        }
    }

    private void validateRoles(Set<String> roles) {
        if (roles == null || roles.isEmpty() || !roles().containsAll(roles)) {
            throw new IllegalArgumentException("Papéis inválidos: " + roles);
        }
        if (!roles.contains(ROLE_MEMBER)) {
            throw new IllegalArgumentException("Todo vínculo de pesquisa deve ter o papel MEMBER.");
        }
    }

    private ProfileSnapshot snapshot(ResearcherProfile profile) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("interest_areas", profile.getInterestAreas());
        values.put("authorId", profile.getAuthorId());
        values.put("orcid", profile.getOrcid());
        return new ProfileSnapshot(profile.getUserId(), values);
    }

    private MembershipSnapshot snapshot(ResearchMembership membership) {
        Map<String, Object> attrs = read(membership.getUser().getId())
                .map(ProfileSnapshot::attributes)
                .orElseGet(Map::of);
        return new MembershipSnapshot(
                membership.getUser().getId(),
                membership.getResearchGroup().getGroup_id(),
                membership.roles(),
                attrs);
    }

    private String[] strings(Object value) {
        if (value == null) return new String[0];
        if (value instanceof String[] array) return array;
        if (value instanceof Collection<?> collection) {
            return collection.stream().filter(Objects::nonNull).map(String::valueOf).toArray(String[]::new);
        }
        return new String[]{String.valueOf(value)};
    }

    private String text(Object value) {
        if (value == null) return null;
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }
}
