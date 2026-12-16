package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class FanUserViewAssembler {

    private final AccountProfile accountProfile;

    public FanUserResponse toResponse(User user) {
        Map<String, Object> attrs = accountProfile.read(user.getId());
        String[] groups = accountProfile.memberships(user.getId()).toArray(String[]::new);

        return new FanUserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                (String) attrs.get("favorite_team"),
                (String[]) attrs.getOrDefault("followed_teams", new String[0]),
                (String[]) attrs.getOrDefault("followed_leagues", new String[0]),
                user.getVerificationLevel(),
                user.getInstitutionalDomain(),
                groups,
                attrs);
    }
}
