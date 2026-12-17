package br.ufrn.dimap.siglab.framework.profile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public record MembershipSnapshot(
        Long userId,
        String scopeId,
        Set<String> roles,
        Map<String, Object> attributes
) {
    public MembershipSnapshot {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        attributes = attributes == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
