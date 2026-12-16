package br.ufrn.dimap.siglab.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record GoogleLoginRequest(
        @NotBlank String credential,
        String favoriteTeam,
        String[] followedTeams,
        String[] followedLeagues,
        Map<String, Object> profile) {
    public Map<String, Object> profileAttributes() {
        String legacyFavorite = favoriteTeam;
        if (profile == null && (legacyFavorite == null || legacyFavorite.isBlank())) {
            legacyFavorite = "Não informado";
        }
        return FanProfileInput.attributes(profile, legacyFavorite, followedTeams, followedLeagues);
    }
}
