package br.ufrn.dimap.siglab.framework.profile;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class UserProfileRegistry {

    private final Map<String, UserProfileDefinition> definitions;

    public UserProfileRegistry(List<UserProfileDefinition> definitions) {
        this.definitions = definitions.stream()
                .collect(Collectors.toUnmodifiableMap(
                        UserProfileDefinition::key,
                        Function.identity()));
    }

    public UserProfileDefinition require(String key) {
        UserProfileDefinition definition = definitions.get(key);
        if (definition == null) {
            throw new IllegalArgumentException("Perfil não registrado: " + key);
        }
        return definition;
    }

    public List<UserProfileDefinition> all() {
        return List.copyOf(definitions.values());
    }
}
