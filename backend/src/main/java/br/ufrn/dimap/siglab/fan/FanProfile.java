package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "fan_profile")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FanProfile implements Persistable<Long> {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @MapsId
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Column(name = "favorite_team", nullable = false)
    private String favoriteTeam;

    @Column(name = "followed_teams")
    private String[] followedTeams;

    @Column(name = "followed_leagues")
    private String[] followedLeagues;

    @Builder.Default
    @Transient
    private boolean isNew = true;

    @PostLoad
    @PrePersist
    void markNotNew() { this.isNew = false; }

    @Override
    public Long getId() { return userId; }

    @Override
    public boolean isNew() { return isNew; }
}
