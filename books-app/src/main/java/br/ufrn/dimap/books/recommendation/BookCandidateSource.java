package br.ufrn.dimap.books.recommendation;

import br.ufrn.dimap.books.recommendation.BookSocialRecommendation.Candidate;
import br.ufrn.dimap.books.recommendation.BookSocialRecommendation.CandidateSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class BookCandidateSource implements CandidateSource {
    private final Queries queries;

    public BookCandidateSource(Queries queries) {
        this.queries = queries;
    }

    @Override
    public Favorites favorites(Long userId) {
        return queries.favorites(userId);
    }

    @Override
    public void forEachEligiblePerson(Long userId, Consumer<Candidate<Long>> accept) {
        try (Stream<PersonRow> rows = queries.eligiblePeople(userId)) {
            rows.forEach(row -> accept.accept(
                    new Candidate<>(row.id(), row.activityAt(), row.favorites().worksAndAuthors(),
                            row.favorites().genres())));
        }
    }

    @Override
    public void forEachEligibleGroup(Long userId, Consumer<Candidate<String>> accept) {
        try (Stream<GroupRow> rows = queries.eligibleGroups(userId)) {
            rows.forEach(row -> {
                List<String> fields = new ArrayList<>();
                fields.add(row.name());
                fields.add(row.description());
                accept.accept(new Candidate<>(row.id(), row.activityAt(), fields, fields));
            });
        }
    }

    @Override
    public void forEachEligiblePost(
            Long userId, boolean followedOnly, Consumer<Candidate<Long>> accept) {
        try (Stream<PostRow> rows = queries.eligiblePosts(userId, followedOnly)) {
            rows.forEach(row -> {
                List<String> fields = new ArrayList<>(row.tags());
                fields.add(row.title());
                accept.accept(new Candidate<>(row.id(), row.createdAt(), fields, fields));
            });
        }
    }

    public interface Queries {
        Favorites favorites(Long userId);

        Stream<PersonRow> eligiblePeople(Long userId);

        Stream<GroupRow> eligibleGroups(Long userId);

        Stream<PostRow> eligiblePosts(Long userId, boolean followedOnly);
    }

    public record Favorites(List<String> titles, List<String> authors, List<String> genres) {
        public List<String> worksAndAuthors() {
            List<String> fields = new ArrayList<>(titles);
            fields.addAll(authors);
            return fields;
        }
    }

    public record PersonRow(Long id, LocalDateTime activityAt, Favorites favorites) {}

    public record GroupRow(
            String id, LocalDateTime activityAt, String name, String description) {}

    public record PostRow(Long id, LocalDateTime createdAt, String title, List<String> tags) {}
}
