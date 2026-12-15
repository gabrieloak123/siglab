package br.ufrn.dimap.siglab.framework.profile;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class AccountProfile {
    private final UserProfileDefinition definition;

    public AccountProfile(UserProfileRegistry registry,
                          @Value("${app.profile.default-key}") String defaultKey) {
        this.definition = registry.require(defaultKey);
    }

    public void create(Long userId, Map<String, Object> attributes) {
        definition.writeFromAccount(userId, attributes == null ? Map.of() : attributes);
    }

    public void update(Long userId, Map<String, Object> attributes) {
        if (attributes != null && !attributes.isEmpty()) {
            definition.writeFromAccount(userId, attributes);
        }
    }

    public Map<String, Object> read(Long userId) {
        return definition.read(userId).map(ProfileSnapshot::attributes).orElseGet(Map::of);
    }

    public List<String> memberships(Long userId) {
        return definition.membershipsOf(userId).stream().map(MembershipSnapshot::scopeId).sorted().toList();
    }
}
