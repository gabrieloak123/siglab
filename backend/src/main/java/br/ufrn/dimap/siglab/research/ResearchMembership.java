package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.framework.profile.UserMembership;
import br.ufrn.dimap.siglab.framework.profile.UserMembershipId;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "user_research_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearchMembership implements UserMembership, Persistable<ResearchMembershipId> {

    @EmbeddedId
    @AttributeOverrides({
            @AttributeOverride(name = "userId", column = @Column(name = "user_id", insertable = false, updatable = false)),
            @AttributeOverride(name = "groupId", column = @Column(name = "group_id", insertable = false, updatable = false))
    })
    private ResearchMembershipId id;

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
    private ResearchGroup researchGroup;

    @Column(name = "is_leader", nullable = false)
    private boolean leader;

    @Builder.Default
    @Transient
    private boolean isNew = true;

    @PostLoad
    @PrePersist
    void markNotNew() {
        this.isNew = false;
    }

    public ResearchMembership(User user, ResearchGroup researchGroup, boolean leader) {
        this.user = user;
        this.researchGroup = researchGroup;
        this.leader = leader;
        this.id = new ResearchMembershipId(user.getId(), researchGroup.getGroup_id());
        this.isNew = true;
    }

    @Override
    public ResearchMembershipId getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @Override
    public UserMembershipId membershipId() {
        return id;
    }

    @Override
    public Long userId() {
        return id.getUserId();
    }

    @Override
    public String scopeId() {
        return id.getGroupId();
    }

    @Override
    public Set<String> roles() {
        Set<String> roles = new LinkedHashSet<>();
        roles.add(ResearchProfileDefinition.ROLE_MEMBER);
        if (leader) {
            roles.add(ResearchProfileDefinition.ROLE_LEADER);
        }
        return Set.copyOf(roles);
    }
}
