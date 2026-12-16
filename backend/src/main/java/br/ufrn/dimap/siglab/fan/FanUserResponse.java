package br.ufrn.dimap.siglab.fan;

import java.util.Map;

public record FanUserResponse(
        Long id,
        String email,
        String name,
        String favoriteTeam,
        String[] followedTeams,
        String[] followedLeagues,
        String verificationLevel,
        String institutionalDomain,
        String[] groups,
        Map<String, Object> profile
) {}
