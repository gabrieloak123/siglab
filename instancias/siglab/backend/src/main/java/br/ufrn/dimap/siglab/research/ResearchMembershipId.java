package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.framework.profile.UserMembershipId;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearchMembershipId implements UserMembershipId {

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "group_id")
    private String groupId;

    @Override
    public Long userId() {
        return userId;
    }

    @Override
    public String scopeId() {
        return groupId;
    }
}
