package br.ufrn.dimap.siglab.dto;

import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.model.User;
import java.util.List;
import java.util.Map;

public record AccountResponse(Long id, String email, String name, String verificationLevel,
                              String institutionalDomain, List<String> groups, Map<String, Object> profile) {

    public static AccountResponse from(User user, AccountProfile profile) {
        return new AccountResponse(user.getId(), user.getEmail(), user.getName(),
                user.getVerificationLevel(), user.getInstitutionalDomain(),
                profile.memberships(user.getId()), profile.read(user.getId()));
    }
}
