package br.ufrn.dimap.books.profile;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

record ReaderFavoriteChanges(
        Optional<List<Long>> bookIds,
        Optional<List<Long>> authorIds,
        Optional<List<String>> genres) {
    private static final Set<String> FIELDS =
            Set.of("favoriteBookIds", "favoriteAuthorIds", "favoriteGenres");

    static ReaderFavoriteChanges parse(Map<String, Object> values) {
        for (String key : values.keySet()) {
            if (!FIELDS.contains(key)) {
                throw new IllegalArgumentException("Atributo de perfil não editável: " + key);
            }
        }
        return new ReaderFavoriteChanges(
                list(values, "favoriteBookIds", ReaderFavoriteChanges::positiveId),
                list(values, "favoriteAuthorIds", ReaderFavoriteChanges::positiveId),
                list(values, "favoriteGenres", ReaderFavoriteChanges::genre));
    }

    private static <T> Optional<List<T>> list(
            Map<String, Object> values, String field, Function<Object, T> convert) {
        if (!values.containsKey(field)) {
            return Optional.empty();
        }
        if (!(values.get(field) instanceof List<?> entries)) {
            throw new IllegalArgumentException(field + " deve ser uma lista.");
        }
        return Optional.of(entries.stream().map(convert).distinct().toList());
    }

    private static Long positiveId(Object value) {
        if (value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger) {
            try {
                long id = new BigInteger(value.toString()).longValueExact();
                if (id > 0) {
                    return id;
                }
            } catch (ArithmeticException ex) {
                throw new IllegalArgumentException("ID do catálogo fora do intervalo suportado.", ex);
            }
        }
        throw new IllegalArgumentException("Os IDs do catálogo devem ser inteiros positivos.");
    }

    private static String genre(Object value) {
        if (value instanceof String text && !text.isBlank()) {
            return text.strip();
        }
        throw new IllegalArgumentException("Cada gênero favorito deve ser um texto não vazio.");
    }
}
