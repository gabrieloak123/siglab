package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.framework.profile.UserMembership;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "user_fan_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FanMembership implements UserMembership, Persistable<FanMembershipId> {

    @EmbeddedId
    @AttributeOverrides({
            @AttributeOverride(name = "userId", column = @Column(name = "user_id", insertable = false, updatable = false)),
            @AttributeOverride(name = "groupId", column = @Column(name = "group_id", insertable = false, updatable = false))
    })
    private FanMembershipId id;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @MapsId("groupId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", referencedColumnName = "group_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private FanGroup fanGroup;

    @Column(name = "is_leader", nullable = false)
    private boolean leader;

    @Builder.Default
    @Transient
    private boolean isNew = true;

    @PostLoad
    @PrePersist
    void markNotNew() { this.isNew = false; }

    public FanMembership(User user, FanGroup fanGroup, boolean leader) {
        this.user = user;
        this.fanGroup = fanGroup;
        this.leader = leader;
        this.id = new FanMembershipId(user.getId(), fanGroup.getGroup_id());
        this.isNew = true;
    }

    @Override
    public FanMembershipId getId() { return id; }

    @Override
    public boolean isNew() { return isNew; }

    @Override
    public FanMembershipId membershipId() { return id; }

    @Override
    public Long userId() { return id.getUserId(); }

    @Override
    public String scopeId() { return id.getGroupId(); }

    @Override
    public Set<String> roles() {
        Set<String> roles = new LinkedHashSet<>();
        roles.add(FanProfileDefinition.ROLE_MEMBER);
        if (leader) roles.add(FanProfileDefinition.ROLE_LEADER);
        return Set.copyOf(roles);
    }
}
