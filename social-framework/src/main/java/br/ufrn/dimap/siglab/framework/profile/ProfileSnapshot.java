package br.ufrn.dimap.siglab.framework.profile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record ProfileSnapshot(Long userId, Map<String, Object> attributes) {
    public ProfileSnapshot {
        attributes = attributes == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
    }

    public static ProfileSnapshot empty(Long userId) {
        return new ProfileSnapshot(userId, Map.of());
    }
}
