package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.framework.profile.MembershipSnapshot;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class ResearchUserViewAssembler {

    private final ResearchProfileDefinition research;

    public ResearchUserResponse toResponse(User user) {
        ProfileSnapshot profile = research.read(user.getId())
                .orElseGet(() -> ProfileSnapshot.empty(user.getId()));
        Map<String, Object> attrs = profile.attributes();

        String[] groups = research.membershipsOf(user.getId()).stream()
                .map(MembershipSnapshot::scopeId)
                .sorted()
                .toArray(String[]::new);

        return new ResearchUserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                (String[]) attrs.getOrDefault("interest_areas", new String[0]),
                (String) attrs.get("authorId"),
                (String) attrs.get("orcid"),
                user.getVerificationLevel(),
                user.getInstitutionalDomain(),
                groups);
    }
}
