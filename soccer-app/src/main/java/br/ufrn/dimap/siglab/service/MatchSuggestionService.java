package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.dto.MatchSuggestionDTO;
import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.integration.EmbeddingClient;
import br.ufrn.dimap.siglab.integration.FootballApiClient;
import br.ufrn.dimap.siglab.integration.FootballApiClient.Fixture;
import br.ufrn.dimap.siglab.integration.FootballApiClient.LeagueRef;
import br.ufrn.dimap.siglab.integration.FootballApiClient.TeamRef;
import br.ufrn.dimap.siglab.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.*;
import java.util.*;

@Service
public class MatchSuggestionService {
    private static final Logger log = LoggerFactory.getLogger(MatchSuggestionService.class);
    static final Duration CACHE_TTL = Duration.ofHours(6);
    static final int LIMIT = 8;
    static final int MAX_SUBJECTS = 8;

    private final FootballApiClient api;
    private final MatchRepository matches;
    private final EmbeddingClient embeddings;
    private final FanProfileDefinition fanProfile;
    private final LocalDate configuredFrom;
    private final LocalDate configuredTo;
    private final Integer configuredSeason;

    public MatchSuggestionService(FootballApiClient api, MatchRepository matches, EmbeddingClient embeddings,
                                  FanProfileDefinition fanProfile,
                                  @Value("${soccer.api.from:}") String from,
                                  @Value("${soccer.api.to:}") String to,
                                  @Value("${soccer.api.season:}") String season) {
        this.api = api; this.matches = matches; this.embeddings = embeddings; this.fanProfile = fanProfile;
        this.configuredFrom = from == null || from.isBlank() ? null : LocalDate.parse(from);
        this.configuredTo = to == null || to.isBlank() ? null : LocalDate.parse(to);
        this.configuredSeason = season == null || season.isBlank() ? null : Integer.valueOf(season);
    }

    public List<MatchSuggestionDTO> recommend(Long userId) {
        var snap = fanProfile.read(userId).orElseThrow(() -> new AuthenticationRequiredException("Entre para continuar."));
        String fav = str(snap.attributes().get("favorite_team"));
        String[] teams = arr(snap.attributes().get("followed_teams"));
        String[] leagues = arr(snap.attributes().get("followed_leagues"));
        List<String> teamSubjects = subjects(fav, teams);
        List<String> leagueSubjects = subjects(null, leagues);
        LinkedHashSet<String> all = new LinkedHashSet<>();
        all.addAll(teamSubjects); all.addAll(leagueSubjects);
        if (all.isEmpty()) return List.of();

        // Plano Free da API-Football permite temporadas 2022-2024; por padrão ancoramos em 2023 para retornar dados reais.
        LocalDate from = configuredFrom != null ? configuredFrom : LocalDate.now().withYear(2023);
        LocalDate to = configuredTo != null ? configuredTo : from.plusDays(7); // máx. 1 semana adiante
        int season = configuredSeason != null ? configuredSeason : from.getYear();
        ensureFresh(teamSubjects, leagueSubjects, from, to, season);

        float[] profile = embeddings.embed(profileText(fav, teams, leagues));
        OffsetDateTime start = from.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime end = to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC); // inclusivo no dia "to"

        Set<String> wanted = new HashSet<>();
        teamSubjects.forEach(s -> wanted.add(norm(s)));
        leagueSubjects.forEach(s -> wanted.add(norm(s)));

        // filtra aos assuntos do usuário para não sugerir jogos "nada a ver" (pool global de matches)
        return matches.ranked(profile, start, end, 50).stream()
                .filter(m -> matchesSubject(m, wanted))
                .limit(LIMIT)
                .map(m -> new MatchSuggestionDTO(m.id(), m.leagueName(), m.homeTeam(), m.awayTeam(),
                        m.matchDate(), m.venue(), m.status(), m.round(), m.homeGoals(), m.awayGoals()))
                .toList();
    }

    private boolean matchesSubject(MatchRepository.StoredMatch m, Set<String> wanted) {
        String home = norm(m.homeTeam());
        String away = norm(m.awayTeam());
        String league = norm(m.leagueName());
        for (String s : wanted) {
            if (s.isBlank()) continue;
            if (home.equals(s) || away.equals(s)) return true;
            if (home.contains(s) || s.contains(home)) return true;
            if (away.contains(s) || s.contains(away)) return true;
            if (league.equals(s) || league.contains(s) || s.contains(league)) return true;
        }
        return false;
    }

    private void ensureFresh(List<String> teamSubjects, List<String> leagueSubjects, LocalDate from, LocalDate to, int season) {
        LocalDateTime staleBefore = LocalDateTime.now().minus(CACHE_TTL);
        int budget = MAX_SUBJECTS;
        for (String subject : teamSubjects) {
            if (budget-- <= 0) break;
            if (isFresh(subject, staleBefore)) continue;
            try {
                refreshTeam(subject, from, to, season);
            } catch (Exception e) {
                log.warn("Falha ao atualizar jogos do time '{}': {}", subject, e.getMessage());
                matches.markRefreshed(subject, LocalDateTime.now()); // evita martelar a API por um assunto inválido
            }
        }
        for (String subject : leagueSubjects) {
            if (budget-- <= 0) break;
            if (isFresh(subject, staleBefore)) continue;
            try {
                refreshLeague(subject, from, to, season);
            } catch (Exception e) {
                log.warn("Falha ao atualizar jogos da liga '{}': {}", subject, e.getMessage());
                matches.markRefreshed(subject, LocalDateTime.now());
            }
        }
    }

    private boolean isFresh(String subject, LocalDateTime staleBefore) {
        return matches.refreshedAt(subject).map(r -> r.isAfter(staleBefore)).orElse(false);
    }

    private void refreshTeam(String subject, LocalDate from, LocalDate to, int season) {
        List<Fixture> fixtures = new ArrayList<>();
        TeamRef team = pickTeam(subject, api.searchTeams(subject));
        if (team != null) fixtures.addAll(api.teamFixtures(team.id(), season, from, to));
        store(subject, fixtures);
    }

    private void refreshLeague(String subject, LocalDate from, LocalDate to, int season) {
        List<Fixture> fixtures = new ArrayList<>();
        LeagueRef league = pickLeague(subject, api.searchLeagues(subject));
        if (league != null) fixtures.addAll(api.leagueFixtures(league.id(), season, from, to));
        store(subject, fixtures);
    }

    private void store(String subject, List<Fixture> fixtures) {
        if (!fixtures.isEmpty()) {
            List<String> texts = fixtures.stream().map(this::fixtureText).toList();
            List<float[]> vectors = embeddings.embedBatch(texts);
            for (int i = 0; i < fixtures.size(); i++) matches.upsert(fixtures.get(i), vectors.get(i));
        }
        matches.markRefreshed(subject, LocalDateTime.now());
    }

    private String fixtureText(Fixture f) {
        return String.join(". ", List.of(
                nvl(f.homeTeam()) + " vs " + nvl(f.awayTeam()),
                "Liga: " + nvl(f.leagueName()),
                "Rodada: " + nvl(f.round()),
                "Data: " + (f.date() == null ? "" : f.date().toLocalDate().toString()),
                "Local: " + nvl(f.venue())));
    }

    private String profileText(String fav, String[] teams, String[] leagues) {
        return "Torcedor do " + nvl(fav)
                + ". Acompanha os times: " + String.join(", ", teams)
                + ". Acompanha as ligas: " + String.join(", ", leagues) + ".";
    }

    private List<String> subjects(String fav, String[] values) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        addSubjects(out, fav);
        if (values != null) for (String v : values) addSubjects(out, v);
        return new ArrayList<>(out);
    }

    private void addSubjects(Set<String> out, String value) {
        if (value == null) return;
        // defensivo: aceita valores legados separados por vírgula/ponto e vírgula
        for (String part : value.split("[,;]")) {
            String t = part.trim();
            if (!t.isEmpty()) out.add(t);
        }
    }

    static TeamRef pickTeam(String query, List<TeamRef> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        String q = norm(query);
        for (TeamRef c : candidates) if (norm(c.name()).equals(q)) return c;
        for (TeamRef c : candidates) if (norm(c.name()).contains(q) || q.contains(norm(c.name()))) return c;
        return candidates.get(0);
    }

    static LeagueRef pickLeague(String query, List<LeagueRef> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        String q = norm(query);
        for (LeagueRef c : candidates) if (norm(c.name()).equals(q)) return c;
        for (LeagueRef c : candidates) if (norm(c.name()).contains(q) || q.contains(norm(c.name()))) return c;
        return candidates.get(0);
    }

    static String norm(String v) {
        if (v == null) return "";
        String n = Normalizer.normalize(v, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String[] arr(Object o) { return o instanceof String[] a ? a : new String[0]; }
}
