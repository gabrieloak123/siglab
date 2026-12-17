package br.ufrn.dimap.books.recommendation;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
public class BookRecommendationController {
    private final BookRecommendationService service;

    public BookRecommendationController(BookRecommendationService service) {
        this.service = service;
    }

    @GetMapping("/people")
    public List<Long> people(Principal reader) {
        return service.people(reader.getName());
    }

    @GetMapping("/groups")
    public List<String> groups(Principal reader) {
        return service.groups(reader.getName());
    }

    @GetMapping("/feed")
    public FeedPage<Long> feed(
            Principal reader,
            @RequestParam(name = "followedOnly", defaultValue = "false") boolean followedOnly,
            @RequestParam(name = "cursor", required = false) String cursor) {
        try {
            return service.feed(reader.getName(), followedOnly, cursor);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }
}
