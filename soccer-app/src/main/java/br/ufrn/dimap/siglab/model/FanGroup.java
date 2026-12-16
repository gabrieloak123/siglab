package br.ufrn.dimap.siglab.model;

import br.ufrn.dimap.siglab.fan.FanMembership;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "fan_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FanGroup {

    @Id
    @Column(name = "group_id", nullable = false, unique = true)
    private String group_id;

    @NotBlank
    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "topics")
    private String[] topics;

    @OneToMany(mappedBy = "fanGroup", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @JsonIgnore
    private List<FanMembership> memberships;

    @Transient
    @JsonIgnore
    private User[] members;

    @JsonIgnore
    public String getGroupId() {
        return group_id;
    }

    public void setGroupId(String groupId) {
        this.group_id = groupId;
    }

    @JsonIgnore
    public User[] getMembers() {
        if (members != null) {
            return members;
        }
        if (memberships != null) {
            return memberships.stream()
                    .map(FanMembership::getUser)
                    .filter(Objects::nonNull)
                    .toArray(User[]::new);
        }
        return new User[0];
    }

    public void setMembers(User[] members) {
        this.members = members;
    }
}
