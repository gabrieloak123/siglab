package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.MatchSuggestionDTO;
import br.ufrn.dimap.siglab.service.MatchSuggestionService;
import br.ufrn.dimap.siglab.service.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchSuggestionService matches;
    private final SessionUser session;

    public MatchController(MatchSuggestionService matches, SessionUser session) {
        this.matches = matches;
        this.session = session;
    }

    @GetMapping("/suggestions")
    public List<MatchSuggestionDTO> suggestions(HttpServletRequest request) {
        return matches.recommend(session.require(request).getId());
    }
}
