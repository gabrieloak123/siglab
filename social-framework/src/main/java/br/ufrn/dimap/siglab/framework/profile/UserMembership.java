package br.ufrn.dimap.siglab.framework.profile;

import java.util.Set;

/** Contrato genérico para vínculos concretos persistidos pelo domínio. */
public interface UserMembership {
    UserMembershipId membershipId();
    Long userId();
    String scopeId();
    Set<String> roles();
}
