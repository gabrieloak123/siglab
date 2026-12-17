package br.ufrn.dimap.siglab.model;

import br.ufrn.dimap.siglab.research.ResearchMembership;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;
import java.util.Objects;

/**
 * Entidade que representa um Grupo de Pesquisa no sistema SIGLab.
 */
@Entity
@Table(name = "research_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearchGroup {

    @Id
    @Column(name = "group_id", nullable = false, unique = true)
    private String group_id;

    @NotBlank
    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "research_fields")
    private String[] research_fields;

    @OneToMany(mappedBy = "researchGroup", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @JsonIgnore
    private List<ResearchMembership> memberships;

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
    public String[] getResearchFields() {
        return research_fields;
    }

    public void setResearchFields(String[] researchFields) {
        this.research_fields = researchFields;
    }

    @JsonIgnore
    public User[] getMembers() {
        if (members != null) {
            return members;
        }
        if (memberships != null) {
            return memberships.stream()
                    .map(ResearchMembership::getUser)
                    .filter(Objects::nonNull)
                    .toArray(User[]::new);
        }
        return new User[0];
    }

    public void setMembers(User[] members) {
        this.members = members;
    }
}
