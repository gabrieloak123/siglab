package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "researcher_profile")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearcherProfile implements Persistable<Long> {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Column(name = "interest_areas")
    private String[] interestAreas;

    @Column(name = "author_id", unique = true)
    private String authorId;

    @Column(name = "orcid", unique = true)
    private String orcid;

    @Builder.Default
    @Transient
    private boolean isNew = true;

    @PostLoad
    @PrePersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public Long getId() {
        return userId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
