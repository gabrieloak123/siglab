package br.ufrn.dimap.siglab.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO que representa as informações de um membro integrante de um grupo,
 * incluindo o indicador de liderança.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupMemberDTO {
    private Long id;
    private String email;
    private String name;
    private String favoriteTeam;
    @JsonProperty("followed_teams")
    private String[] followedTeams;
    @JsonProperty("followed_leagues")
    private String[] followedLeagues;
    @JsonProperty("isLeader")
    private boolean isLeader;
}
