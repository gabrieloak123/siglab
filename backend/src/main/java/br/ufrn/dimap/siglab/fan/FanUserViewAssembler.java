package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.framework.profile.MembershipSnapshot;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class FanUserViewAssembler {

    private final FanProfileDefinition fanProfile;

    public FanUserResponse toResponse(User user) {
        ProfileSnapshot profile = fanProfile.read(user.getId())
                .orElseGet(() -> ProfileSnapshot.empty(user.getId()));
        Map<String, Object> attrs = profile.attributes();

        String[] groups = fanProfile.membershipsOf(user.getId()).stream()
                .map(MembershipSnapshot::scopeId)
                .sorted()
                .toArray(String[]::new);

        return new FanUserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                (String) attrs.get("favorite_team"),
                (String[]) attrs.getOrDefault("followed_teams", new String[0]),
                (String[]) attrs.getOrDefault("followed_leagues", new String[0]),
                user.getVerificationLevel(),
                user.getInstitutionalDomain(),
                groups);
    }
}
