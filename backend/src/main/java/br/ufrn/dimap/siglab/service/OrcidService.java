package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;
import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher events;

    public OrcidService(OrcidIdentityProvider orcid, UserRepository users,
                        TransactionTemplate transaction, UserProfileRegistry profiles, ApplicationEventPublisher events) {
        this.orcid = orcid;
        this.users = users;
        this.transaction = transaction;
        this.profiles = profiles;
        this.events = events;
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
            events.publishEvent(new RecommendationChange(PROFILE_CHANGED, userId.toString(), userId));
        });
    }
}
