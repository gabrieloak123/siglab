package br.ufrn.dimap.books.recommendation;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@Transactional(readOnly = true)
public class BookRecommendationController {
    private static final int FEED_PAGE_SIZE = 20;

    private final SocialRecommendation recommendation;
    private final JdbcClient jdbc;

    public BookRecommendationController(SocialRecommendation recommendation, JdbcClient jdbc) {
        this.recommendation = recommendation;
        this.jdbc = jdbc;
    }

    @GetMapping("/people")
    public List<Long> people(Principal reader) {
        return recommendation.people(readerId(reader));
    }

    @GetMapping("/groups")
    public List<String> groups(Principal reader) {
        return recommendation.groups(readerId(reader));
    }

    @GetMapping("/feed")
    public FeedPage<Long> feed(
            Principal reader,
            @RequestParam(name = "followedOnly", defaultValue = "false") boolean followedOnly,
            @RequestParam(name = "cursor", required = false) String cursor) {
        Long userId = readerId(reader);
        try {
            return recommendation.posts(userId, followedOnly, cursor, FEED_PAGE_SIZE);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    private Long readerId(Principal reader) {
        return jdbc.sql("SELECT id FROM readers WHERE email = :email")
                .param("email", reader.getName())
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
