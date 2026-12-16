package br.ufrn.dimap.siglab.dto;

import java.time.OffsetDateTime;

public record MatchSuggestionDTO(
        Long id,
        String leagueName,
        String homeTeam,
        String awayTeam,
        OffsetDateTime matchDate,
        String venue,
        String status,
        String round,
        Integer homeGoals,
        Integer awayGoals
) {}
