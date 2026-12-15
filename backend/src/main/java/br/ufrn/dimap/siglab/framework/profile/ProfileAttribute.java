package br.ufrn.dimap.siglab.framework.profile;

public record ProfileAttribute(
        String key,
        String label,
        Kind kind,
        boolean required,
        int maxItems
) {
    public enum Kind {
        TEXT,
        TEXT_LIST,
        NUMBER_LIST,
        NUMBER,
        BOOLEAN,
        URL
    }
}
