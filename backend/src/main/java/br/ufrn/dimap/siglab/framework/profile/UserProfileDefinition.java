package br.ufrn.dimap.siglab.framework.profile;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Ponto de extensão para perfis de usuário.
 *
 * O framework chama este contrato; a implementação concreta pertence ao domínio.
 * Papéis são parte fixa do perfil: toda implementação declara os papéis válidos
 * e sabe interpretar/alterar papéis nos vínculos.
 */
public interface UserProfileDefinition {

    /** Identificador estável do perfil. Ex.: "research". */
    String key();

    /** Metadados dos atributos do perfil. */
    List<ProfileAttribute> attributes();

    /** Papéis válidos para vínculos deste perfil. */
    Set<String> roles();

    Optional<ProfileSnapshot> read(Long userId);

    ProfileSnapshot write(Long userId, Map<String, Object> values);

    default ProfileSnapshot writeFromAccount(Long userId, Map<String, Object> attributes) {
        return write(userId, attributes);
    }

    List<MembershipSnapshot> membershipsOf(Long userId);

    List<MembershipSnapshot> membersOf(String scopeId);

    Optional<MembershipSnapshot> membership(Long userId, String scopeId);

    MembershipSnapshot join(Long userId, String scopeId, Set<String> roles);

    MembershipSnapshot changeRoles(Long userId, String scopeId, Set<String> roles);

    void leave(Long userId, String scopeId);

    /**
     * Permite ao domínio bloquear exclusão da conta por invariantes próprios,
     * por exemplo "último líder do grupo".
     */
    void beforeUserDeleted(Long userId);

    default boolean isMember(Long userId, String scopeId) {
        return membership(userId, scopeId).isPresent();
    }

    default boolean hasRole(Long userId, String scopeId, String role) {
        return membership(userId, scopeId)
                .map(m -> m.hasRole(role))
                .orElse(false);
    }

    default long countWithRole(String scopeId, String role) {
        return membersOf(scopeId).stream()
                .filter(m -> m.hasRole(role))
                .count();
    }

    /** Tópicos públicos do perfil (ex.: áreas de interesse), usados por fluxos genéricos como follow. */
    default List<String> publicTopics(Long userId) {
        return List.of();
    }
}
