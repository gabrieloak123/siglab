package br.ufrn.dimap.siglab.fan;

public record FanUserResponse(
        Long id,
        String email,
        String name,
        String favoriteTeam,
        String[] followedTeams,
        String[] followedLeagues,
        String verificationLevel,
        String institutionalDomain,
        String[] groups
) {}
