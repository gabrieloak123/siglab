package br.ufrn.dimap.books.recommendation;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class BookRecommendationService {
    private static final int FEED_PAGE_SIZE = 20;

    private final SocialRecommendation recommendation;
    private final JdbcClient jdbc;

    public BookRecommendationService(SocialRecommendation recommendation, JdbcClient jdbc) {
        this.recommendation = recommendation;
        this.jdbc = jdbc;
    }

    public List<Long> people(String email) {
        return recommendation.people(readerId(email));
    }

    public List<String> groups(String email) {
        return recommendation.groups(readerId(email));
    }

    public FeedPage<Long> feed(String email, boolean followedOnly, String cursor) {
        return recommendation.posts(readerId(email), followedOnly, cursor, FEED_PAGE_SIZE);
    }

    private Long readerId(String email) {
        return jdbc.sql("SELECT id FROM readers WHERE email = :email")
                .param("email", email)
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
