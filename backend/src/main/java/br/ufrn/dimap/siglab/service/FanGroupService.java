package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;

import br.ufrn.dimap.siglab.dto.GroupMemberDTO;
import br.ufrn.dimap.siglab.dto.InviteResponseDTO;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.fan.FanMembership;
import br.ufrn.dimap.siglab.fan.FanMembershipId;
import br.ufrn.dimap.siglab.fan.FanMembershipRepository;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.GroupInvite;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.FanGroupRepository;
import br.ufrn.dimap.siglab.repository.GroupInviteRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class FanGroupService {

    private final FanGroupRepository fanGroupRepository;
    private final FanMembershipRepository memberships;
    private final FanProfileDefinition fanProfile;
    private final UserRepository userRepository;
    private final GroupInviteRepository groupInviteRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    public FanGroupService(FanGroupRepository fanGroupRepository,
                           FanMembershipRepository memberships,
                           FanProfileDefinition fanProfile,
                           UserRepository userRepository,
                           GroupInviteRepository groupInviteRepository,
                           PasswordEncoder passwordEncoder,
                           ApplicationEventPublisher events) {
        this.fanGroupRepository = fanGroupRepository;
        this.memberships = memberships;
        this.fanProfile = fanProfile;
        this.userRepository = userRepository;
        this.groupInviteRepository = groupInviteRepository;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<FanGroup> findAll() { return fanGroupRepository.findAll(); }

    @Transactional(readOnly = true)
    public Optional<FanGroup> findById(String groupId) { return fanGroupRepository.findById(groupId); }

    @Transactional
    public FanGroup save(FanGroup group) {
        group.setTopics(normalizeTopics(group.getTopics()));
        if (group.getGroup_id() != null && !group.getGroup_id().isBlank()) {
            String trimmedId = group.getGroup_id().trim();
            group.setGroup_id(trimmedId);
            if (fanGroupRepository.existsById(trimmedId)) {
                throw new ConflictException("Já existe um grupo cadastrado com o ID: " + trimmedId);
            }
        }
        FanGroup saved = fanGroupRepository.saveAndFlush(group);
        events.publishEvent(new RecommendationChange(GROUP_CHANGED, saved.getGroup_id(), null));
        return saved;
    }

    @Transactional
    public FanGroup createForUser(FanGroup group, String email) {
        FanGroup saved = save(group);
        setMemberLeadership(saved.getGroup_id(), email, true);
        return saved;
    }

    @Transactional(readOnly = true)
    public void requireLeader(String groupId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + email));
        if (!fanProfile.hasRole(user.getId(), groupId, FanProfileDefinition.ROLE_LEADER))
            throw new AccessDeniedException("Apenas líderes do grupo podem executar esta ação.");
    }

    @Transactional
    public FanGroup update(String groupId, FanGroup groupDetails) {
        return fanGroupRepository.findById(groupId)
                .map(group -> {
                    group.setName(groupDetails.getName());
                    group.setTopics(normalizeTopics(groupDetails.getTopics()));
                    if (groupDetails.getMembers() != null) group.setMembers(groupDetails.getMembers());
                    FanGroup saved = fanGroupRepository.save(group);
                    events.publishEvent(new RecommendationChange(GROUP_CHANGED, saved.getGroup_id(), null));
                    return saved;
                })
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId));
    }

    @Transactional
    public void deleteById(String groupId, String leaderEmail, String leaderPassword) {
        if (!fanGroupRepository.existsById(groupId))
            throw new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId);
        if (leaderEmail == null || leaderEmail.isBlank())
            throw new AccessDeniedException("Acesso negado: a identificação do usuário líder é obrigatória para excluir o grupo.");

        User leader = userRepository.findByEmail(leaderEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário líder não encontrado com o e-mail: " + leaderEmail));
        if (!fanProfile.hasRole(leader.getId(), groupId, FanProfileDefinition.ROLE_LEADER))
            throw new AccessDeniedException("Acesso negado: apenas líderes do grupo podem excluí-lo.");
        if (leaderPassword == null || leaderPassword.isBlank())
            throw new AccessDeniedException("A confirmação da senha do usuário líder é obrigatória para excluir o grupo.");
        if (!passwordEncoder.matches(leaderPassword, leader.getPassword()))
            throw new AccessDeniedException("Senha incorreta. Não foi possível excluir o grupo.");

        groupInviteRepository.deleteByGroupId(groupId);
        memberships.deleteAll(memberships.findByIdGroupId(groupId));
        fanGroupRepository.deleteById(groupId);
        events.publishEvent(new RecommendationChange(GROUP_DELETED, groupId, leader.getId()));
    }

    @Transactional(readOnly = true)
    public List<GroupMemberDTO> findMembersByGroupId(String groupId) {
        if (!fanGroupRepository.existsById(groupId))
            throw new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId);

        List<GroupMemberDTO> result = new ArrayList<>();
        for (FanMembership m : memberships.findByIdGroupId(groupId)) {
            if (m.getUser() == null) continue;
            User user = m.getUser();
            String[] followedTeams = (String[]) fanProfile.read(user.getId())
                    .map(p -> p.attributes().get("followed_teams")).orElse(new String[0]);
            String[] followedLeagues = (String[]) fanProfile.read(user.getId())
                    .map(p -> p.attributes().get("followed_leagues")).orElse(new String[0]);
            String favoriteTeam = (String) fanProfile.read(user.getId())
                    .map(p -> p.attributes().get("favorite_team")).orElse(null);
            result.add(GroupMemberDTO.builder()
                    .id(user.getId()).email(user.getEmail()).name(user.getName())
                    .favoriteTeam(favoriteTeam)
                    .followedTeams(followedTeams)
                    .followedLeagues(followedLeagues)
                    .isLeader(m.isLeader()).build());
        }
        return result;
    }

    @Transactional
    public GroupMemberDTO setMemberLeadership(String groupId, String userEmail, boolean isLeader) {
        fanGroupRepository.findForUpdate(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId));
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o e-mail: " + userEmail));

        Set<String> roles = isLeader
                ? Set.of(FanProfileDefinition.ROLE_MEMBER, FanProfileDefinition.ROLE_LEADER)
                : Set.of(FanProfileDefinition.ROLE_MEMBER);

        FanMembershipId id = new FanMembershipId(user.getId(), groupId);
        if (!memberships.existsById(id)) {
            fanProfile.join(user.getId(), groupId, roles);
        } else {
            fanProfile.changeRoles(user.getId(), groupId, roles);
        }

        String[] followedTeams = (String[]) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("followed_teams")).orElse(new String[0]);
        String[] followedLeagues = (String[]) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("followed_leagues")).orElse(new String[0]);
        String favoriteTeam = (String) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("favorite_team")).orElse(null);
        return GroupMemberDTO.builder()
                .id(user.getId()).email(user.getEmail()).name(user.getName())
                .favoriteTeam(favoriteTeam).followedTeams(followedTeams).followedLeagues(followedLeagues)
                .isLeader(isLeader).build();
    }

    @Transactional
    public void removeMemberFromGroup(String groupId, String userEmail, String requesterEmail) {
        fanGroupRepository.findForUpdate(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId));
        if (requesterEmail == null || requesterEmail.isBlank())
            throw new AccessDeniedException("Acesso negado: a identificação do usuário solicitante é obrigatória.");
        requireLeader(groupId, requesterEmail);

        User target = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o e-mail: " + userEmail));
        if (memberships.existsById(new FanMembershipId(target.getId(), groupId))) {
            fanProfile.leave(target.getId(), groupId);
        }
    }

    @Transactional
    public InviteResponseDTO generateInviteToken(String groupId, String requesterEmail, Integer expirationDays) {
        fanGroupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId));
        if (requesterEmail == null || requesterEmail.isBlank())
            throw new AccessDeniedException("Acesso negado: a identificação do usuário solicitante é obrigatória.");
        requireLeader(groupId, requesterEmail);

        int days = expirationDays == null ? 7 : expirationDays;
        if (days < 1 || days > 30) throw new IllegalArgumentException("A validade do convite deve ser entre 1 e 30 dias.");
        String token = "INV-" + groupId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusDays(days);

        GroupInvite invite = GroupInvite.builder()
                .token(token).groupId(groupId).createdByEmail(requesterEmail)
                .createdAt(now).expiresAt(expiresAt).used(false).build();
        groupInviteRepository.save(invite);

        return InviteResponseDTO.builder()
                .inviteToken(token).groupId(groupId).createdByEmail(invite.getCreatedByEmail())
                .createdAt(now).expiresAt(expiresAt).build();
    }

    @Transactional
    public GroupMemberDTO joinGroupWithToken(String inviteToken, String userEmail) {
        GroupInvite invite = groupInviteRepository.findByTokenAndUsedFalse(inviteToken)
                .orElseThrow(() -> new IllegalArgumentException("Token de convite inválido ou já utilizado: " + inviteToken));
        if (invite.getExpiresAt().isBefore(LocalDateTime.now()))
            throw new IllegalArgumentException("O token de convite expirou em " + invite.getExpiresAt());

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o e-mail: " + userEmail));
        fanGroupRepository.findById(invite.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + invite.getGroupId()));

        fanProfile.join(user.getId(), invite.getGroupId(), Set.of(FanProfileDefinition.ROLE_MEMBER));
        invite.setUsed(true);
        groupInviteRepository.save(invite);

        String[] followedTeams = (String[]) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("followed_teams")).orElse(new String[0]);
        String[] followedLeagues = (String[]) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("followed_leagues")).orElse(new String[0]);
        String favoriteTeam = (String) fanProfile.read(user.getId())
                .map(p -> p.attributes().get("favorite_team")).orElse(null);
        return GroupMemberDTO.builder()
                .id(user.getId()).email(user.getEmail()).name(user.getName())
                .favoriteTeam(favoriteTeam).followedTeams(followedTeams).followedLeagues(followedLeagues)
                .isLeader(false).build();
    }

    private String[] normalizeTopics(String[] topics) {
        if (topics == null) return new String[0];
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String t : topics) {
            if (t == null) continue;
            String v = t.trim();
            if (!v.isEmpty()) out.add(v);
        }
        return out.toArray(String[]::new);
    }
}
