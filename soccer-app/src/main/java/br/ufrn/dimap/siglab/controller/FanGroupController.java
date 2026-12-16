package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.CreateGroupRequest;
import br.ufrn.dimap.siglab.dto.GroupMemberDTO;
import br.ufrn.dimap.siglab.dto.InviteResponseDTO;
import br.ufrn.dimap.siglab.dto.JoinGroupRequestDTO;
import br.ufrn.dimap.siglab.dto.UpdateGroupRequest;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.service.FanGroupService;
import br.ufrn.dimap.siglab.service.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fan-groups")
@CrossOrigin(origins = "*")
public class FanGroupController {

    private final FanGroupService fanGroupService;
    private final SessionUser sessionUser;

    public FanGroupController(FanGroupService fanGroupService, SessionUser sessionUser) {
        this.fanGroupService = fanGroupService;
        this.sessionUser = sessionUser;
    }

    @GetMapping
    public ResponseEntity<List<FanGroup>> getAllFanGroups() {
        return ResponseEntity.ok(fanGroupService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<FanGroup> getFanGroupById(@PathVariable("id") String groupId) {
        return fanGroupService.findById(groupId)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado com o ID: " + groupId));
    }

    @GetMapping("/{id}/users")
    public ResponseEntity<List<GroupMemberDTO>> getGroupUsers(@PathVariable("id") String groupId) {
        return ResponseEntity.ok(fanGroupService.findMembersByGroupId(groupId));
    }

    @PostMapping("/{groupId}/invites")
    public ResponseEntity<InviteResponseDTO> createInviteToken(
            @PathVariable("groupId") String groupId,
            HttpServletRequest servletRequest,
            @RequestParam(value = "expirationDays", defaultValue = "7") Integer expirationDays) {
        String requesterEmail = sessionUser.require(servletRequest).getEmail();
        InviteResponseDTO invite = fanGroupService.generateInviteToken(groupId, requesterEmail, expirationDays);
        return ResponseEntity.status(HttpStatus.CREATED).body(invite);
    }

    @PostMapping("/join")
    public ResponseEntity<GroupMemberDTO> joinGroupWithToken(@Valid @RequestBody JoinGroupRequestDTO request, HttpServletRequest servletRequest) {
        String email = sessionUser.require(servletRequest).getEmail();
        if (!email.equalsIgnoreCase(request.getUserEmail())) throw new AccessDeniedException("Convite deve ser usado pela conta autenticada.");
        GroupMemberDTO member = fanGroupService.joinGroupWithToken(request.getInviteToken(), email);
        return ResponseEntity.ok(member);
    }

    @PutMapping("/{groupId}/members/{userEmail:.+}/leader")
    public ResponseEntity<GroupMemberDTO> setGroupLeader(
            @PathVariable("groupId") String groupId,
            @PathVariable("userEmail") String userEmail,
            HttpServletRequest servletRequest,
            @RequestParam(defaultValue = "true") boolean isLeader) {
        fanGroupService.requireLeader(groupId, sessionUser.require(servletRequest).getEmail());
        GroupMemberDTO member = fanGroupService.setMemberLeadership(groupId, userEmail, isLeader);
        return ResponseEntity.ok(member);
    }

    @DeleteMapping("/{groupId}/members/{userEmail:.+}")
    public ResponseEntity<Void> removeMemberFromGroup(
            @PathVariable("groupId") String groupId,
            @PathVariable("userEmail") String userEmail,
            HttpServletRequest servletRequest) {
        String requesterEmail = sessionUser.require(servletRequest).getEmail();
        fanGroupService.removeMemberFromGroup(groupId, userEmail, requesterEmail);
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public ResponseEntity<FanGroup> createFanGroup(@Valid @RequestBody CreateGroupRequest body, HttpServletRequest servletRequest) {
        FanGroup group = FanGroup.builder().group_id(body.groupId()).name(body.name().trim()).topics(body.topics()).build();
        FanGroup createdGroup = fanGroupService.createForUser(group, sessionUser.require(servletRequest).getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdGroup);
    }

    @PutMapping("/{id}")
    public ResponseEntity<FanGroup> updateFanGroup(@PathVariable("id") String groupId, @Valid @RequestBody UpdateGroupRequest body, HttpServletRequest servletRequest) {
        fanGroupService.requireLeader(groupId, sessionUser.require(servletRequest).getEmail());
        FanGroup groupDetails = FanGroup.builder().name(body.name().trim()).topics(body.topics()).build();
        FanGroup updatedGroup = fanGroupService.update(groupId, groupDetails);
        return ResponseEntity.ok(updatedGroup);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFanGroup(
            @PathVariable("id") String groupId,
            HttpServletRequest servletRequest,
            @RequestParam(value = "leaderPassword", required = false) String leaderPassword) {
        String requesterEmail = sessionUser.require(servletRequest).getEmail();
        fanGroupService.deleteById(groupId, requesterEmail, leaderPassword);
        return ResponseEntity.noContent().build();
    }
}
