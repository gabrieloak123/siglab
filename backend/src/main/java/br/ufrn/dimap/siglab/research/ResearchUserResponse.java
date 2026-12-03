package br.ufrn.dimap.siglab.research;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ResearchUserResponse(
        Long id,
        String email,
        String name,
        @JsonProperty("interest_areas") String[] interestAreas,
        String authorId,
        String orcid,
        String verificationLevel,
        String institutionalDomain,
        String[] groups
) {}
