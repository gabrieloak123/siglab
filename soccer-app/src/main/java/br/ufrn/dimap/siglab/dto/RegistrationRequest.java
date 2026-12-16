package br.ufrn.dimap.siglab.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record RegistrationRequest(
        @NotBlank @Size(max = 255) String name,
        @Email @NotBlank @Size(max = 255) String email,
        @NotBlank @Size(max = 72) String password,
        String favoriteTeam,
        String[] followedTeams,
        String[] followedLeagues,
        Map<String, Object> profile) {
    public Map<String, Object> profileAttributes() {
        return FanProfileInput.attributes(profile, favoriteTeam, followedTeams, followedLeagues);
    }
}
