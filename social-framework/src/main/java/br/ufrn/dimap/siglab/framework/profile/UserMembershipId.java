package br.ufrn.dimap.siglab.framework.profile;

import java.io.Serializable;

/** Chave genérica de vínculo. scopeId é opaco para o framework. */
public interface UserMembershipId extends Serializable {
    Long userId();
    String scopeId();
}
