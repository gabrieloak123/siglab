package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.integration.OrcidIdentityProvider;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;

@Service
public class OrcidService {
    private final OrcidIdentityProvider orcid;
    private final UserRepository users;
    private final TransactionTemplate transaction;
    private final UserProfileRegistry profiles;

    public OrcidService(OrcidIdentityProvider orcid, UserRepository users,
                        TransactionTemplate transaction, UserProfileRegistry profiles) {
        this.orcid = orcid;
        this.users = users;
        this.transaction = transaction;
        this.profiles = profiles;
    }

    public boolean configured() { return orcid.configured(); }
    public String authorizationUrl(String state) { return orcid.authorizationUrl(state); }

    public void link(Long userId, String code) {
        var identity = orcid.exchange(code);
        transaction.executeWithoutResult(status -> {
            User user = users.findById(userId).orElseThrow(() -> new SecurityException("Sessão inválida."));
            profiles.require(ResearchProfileDefinition.KEY).write(userId, Map.of("orcid", identity.orcid()));
            user.setVerificationLevel("ORCID");
            users.save(user);
        });
    }
}
