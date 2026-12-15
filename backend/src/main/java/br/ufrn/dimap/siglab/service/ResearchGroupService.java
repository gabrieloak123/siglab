package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;
import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.dto.GroupMemberDTO;
import br.ufrn.dimap.siglab.dto.InviteResponseDTO;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.model.GroupInvite;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.GroupInviteRepository;
import br.ufrn.dimap.siglab.repository.ResearchGroupRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.research.ResearchMembership;
import br.ufrn.dimap.siglab.research.ResearchMembershipId;
import br.ufrn.dimap.siglab.research.ResearchMembershipRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ResearchGroupService {

    private final ResearchGroupRepository researchGroupRepository;
    private final ResearchMembershipRepository memberships;
    private final ResearchProfileDefinition research;
    private final UserRepository userRepository;
    private final GroupInviteRepository groupInviteRepository;
    private final PasswordEncoder passwordEncoder;
    private final InterestService interests;
    private final ApplicationEventPublisher events;

    public ResearchGroupService(ResearchGroupRepository researchGroupRepository,
                                ResearchMembershipRepository memberships,
                                ResearchProfileDefinition research,
                                UserRepository userRepository,
                                GroupInviteRepository groupInviteRepository,
                                PasswordEncoder passwordEncoder,
                                InterestService interests, ApplicationEventPublisher events) {
        this.researchGroupRepository = researchGroupRepository;
        this.memberships = memberships;
        this.research = research;
        this.userRepository = userRepository;
        this.groupInviteRepository = groupInviteRepository;
        this.passwordEncoder = passwordEncoder;
        this.interests = interests;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ResearchGroup> findAll() { return researchGroupRepository.findAll(); }

    @Transactional(readOnly = true)
    public Optional<ResearchGroup> findById(String groupId) { return researchGroupRepository.findById(groupId); }

    @Transactional
    public ResearchGroup save(ResearchGroup researchGroup) {
        researchGroup.setResearch_fields(interests.three(researchGroup.getResearch_fields()));
        if (researchGroup.getGroup_id() != null && !researchGroup.getGroup_id().isBlank()) {
            String trimmedId = researchGroup.getGroup_id().trim();
            researchGroup.setGroup_id(trimmedId);
            if (researchGroupRepository.existsById(trimmedId)) {
                throw new ConflictException("Já existe um grupo de pesquisa cadastrado com o ID: " + trimmedId);
            }
        }
        ResearchGroup saved = researchGroupRepository.saveAndFlush(researchGroup);
        events.publishEvent(new RecommendationChange(GROUP_CHANGED, saved.getGroup_id(), null));
        return saved;
    }

    @Transactional
    public ResearchGroup createForUser(ResearchGroup group, String email) {
        ResearchGroup saved = save(group);
        setMemberLeadership(saved.getGroup_id(), email, true);
        return saved;
    }

    @Transactional(readOnly = true)
    public void requireLeader(String groupId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + email));
        if (!research.hasRole(user.getId(), groupId, ResearchProfileDefinition.ROLE_LEADER))
            throw new AccessDeniedException("Apenas líderes do grupo podem executar esta ação.");
    }

    @Transactional
    public ResearchGroup update(String groupId, ResearchGroup groupDetails) {
        return researchGroupRepository.findById(groupId)
                .map(group -> {
                    group.setName(groupDetails.getName());
                    group.setResearch_fields(interests.three(groupDetails.getResearch_fields()));
                    if (groupDetails.getMembers() != null) group.setMembers(groupDetails.getMembers());
                    ResearchGroup saved = researchGroupRepository.save(group);
                    events.publishEvent(new RecommendationChange(GROUP_CHANGED, saved.getGroup_id(), null));
                    return saved;
                })
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId));
    }

    @Transactional
    public void deleteById(String groupId, String leaderEmail, String leaderPassword) {
        if (!researchGroupRepository.existsById(groupId))
            throw new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId);
        if (leaderEmail == null || leaderEmail.isBlank())
            throw new AccessDeniedException("Acesso negado: a identificação do usuário líder é obrigatória para excluir o grupo.");

        User leader = userRepository.findByEmail(leaderEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário líder não encontrado com o e-mail: " + leaderEmail));
        if (!research.hasRole(leader.getId(), groupId, ResearchProfileDefinition.ROLE_LEADER))
            throw new AccessDeniedException("Acesso negado: apenas líderes do grupo podem excluí-lo.");
        if (leaderPassword == null || leaderPassword.isBlank())
            throw new AccessDeniedException("A confirmação da senha do usuário líder é obrigatória para excluir o grupo de pesquisa.");
        if (!passwordEncoder.matches(leaderPassword, leader.getPassword()))
            throw new AccessDeniedException("Senha incorreta. Não foi possível excluir o grupo de pesquisa.");

        groupInviteRepository.deleteByGroupId(groupId);
        memberships.deleteAll(memberships.findByGroupId(groupId));
        researchGroupRepository.deleteById(groupId);
        events.publishEvent(new RecommendationChange(GROUP_DELETED, groupId, leader.getId()));
    }

    @Transactional(readOnly = true)
    public List<GroupMemberDTO> findMembersByGroupId(String groupId) {
        if (!researchGroupRepository.existsById(groupId))
            throw new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId);

        List<GroupMemberDTO> result = new ArrayList<>();
        for (ResearchMembership m : memberships.findByGroupId(groupId)) {
            if (m.getUser() == null) continue;
            User user = m.getUser();
            String[] interestAreas = (String[]) research.read(user.getId())
                    .map(p -> p.attributes().get("interest_areas")).orElse(new String[0]);
            result.add(GroupMemberDTO.builder()
                    .id(user.getId()).email(user.getEmail()).name(user.getName())
                    .interest_areas(interestAreas).isLeader(m.isLeader()).build());
        }
        return result;
    }

    @Transactional
    public GroupMemberDTO setMemberLeadership(String groupId, String userEmail, boolean isLeader) {
        researchGroupRepository.findForUpdate(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId));
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o e-mail: " + userEmail));

        Set<String> roles = isLeader
                ? Set.of(ResearchProfileDefinition.ROLE_MEMBER, ResearchProfileDefinition.ROLE_LEADER)
                : Set.of(ResearchProfileDefinition.ROLE_MEMBER);

        ResearchMembershipId id = new ResearchMembershipId(user.getId(), groupId);
        if (!memberships.existsById(id)) {
            research.join(user.getId(), groupId, roles);
        } else {
            research.changeRoles(user.getId(), groupId, roles);
        }
        events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, groupId, user.getId()));

        String[] interestAreas = (String[]) research.read(user.getId())
                .map(p -> p.attributes().get("interest_areas")).orElse(new String[0]);
        return GroupMemberDTO.builder()
                .id(user.getId()).email(user.getEmail()).name(user.getName())
                .interest_areas(interestAreas).isLeader(isLeader).build();
    }

    @Transactional
    public void removeMemberFromGroup(String groupId, String userEmail, String requesterEmail) {
        researchGroupRepository.findForUpdate(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId));
        if (requesterEmail == null || requesterEmail.isBlank())
            throw new AccessDeniedException("Acesso negado: a identificação do usuário solicitante é obrigatória.");
        requireLeader(groupId, requesterEmail);

        User target = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o e-mail: " + userEmail));
        if (memberships.existsById(new ResearchMembershipId(target.getId(), groupId))) {
            research.leave(target.getId(), groupId);
            events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, groupId, target.getId()));
        }
    }

    @Transactional
    public InviteResponseDTO generateInviteToken(String groupId, String requesterEmail, Integer expirationDays) {
        researchGroupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + groupId));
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
        researchGroupRepository.findById(invite.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Grupo de pesquisa não encontrado com o ID: " + invite.getGroupId()));

        research.join(user.getId(), invite.getGroupId(), Set.of(ResearchProfileDefinition.ROLE_MEMBER));
        events.publishEvent(new RecommendationChange(GROUP_MEMBERSHIP_CHANGED, invite.getGroupId(), user.getId()));
        invite.setUsed(true);
        groupInviteRepository.save(invite);

        String[] interestAreas = (String[]) research.read(user.getId())
                .map(p -> p.attributes().get("interest_areas")).orElse(new String[0]);
        return GroupMemberDTO.builder()
                .id(user.getId()).email(user.getEmail()).name(user.getName())
                .interest_areas(interestAreas).isLeader(false).build();
    }
}
