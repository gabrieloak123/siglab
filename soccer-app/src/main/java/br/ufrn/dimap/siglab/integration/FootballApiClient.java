package br.ufrn.dimap.siglab.integration;

import br.ufrn.dimap.siglab.exception.ExternalServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Component
public class FootballApiClient {
    private final String apiKey;
    private final RestClient client;

    public FootballApiClient(@Value("${soccer.api.key:}") String apiKey,
                             @Value("${soccer.api.base-url:https://v3.football.api-sports.io}") String baseUrl) {
        this.apiKey = apiKey;
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public record TeamRef(int id, String name, String country) {}
    public record LeagueRef(int id, String name, String type, String country, Integer currentSeason) {}
    public record Fixture(long id, String leagueName, Integer season, String homeTeam, String awayTeam,
                          OffsetDateTime date, String venue, String status, String round,
                          Integer homeGoals, Integer awayGoals) {}

    public List<TeamRef> searchTeams(String name) {
        String q = sanitizeSearch(name);
        if (q.isBlank()) return List.of();
        Map<?, ?> body = get("/teams", Map.of("search", q));
        List<TeamRef> out = new ArrayList<>();
        for (Object row : list(body)) {
            Map<?, ?> team = map(map(row).get("team"));
            if (team.get("id") instanceof Number id)
                out.add(new TeamRef(id.intValue(), str(team.get("name")), str(team.get("country"))));
        }
        return out;
    }

    public List<LeagueRef> searchLeagues(String name) {
        String q = sanitizeSearch(name);
        if (q.isBlank()) return List.of();
        Map<?, ?> body = get("/leagues", Map.of("search", q));
        List<LeagueRef> out = new ArrayList<>();
        for (Object row : list(body)) {
            Map<?, ?> league = map(map(row).get("league"));
            Map<?, ?> country = map(map(row).get("country"));
            Integer current = null;
            Object seasonsObj = map(row).get("seasons");
            if (seasonsObj instanceof List<?> seasons) {
                for (Object s : seasons) {
                    Map<?, ?> sm = map(s);
                    if (Boolean.TRUE.equals(sm.get("current")) && sm.get("year") instanceof Number y)
                        current = y.intValue();
                }
                if (current == null && !seasons.isEmpty()) {
                    Map<?, ?> last = map(seasons.get(seasons.size() - 1));
                    if (last.get("year") instanceof Number y) current = y.intValue();
                }
            }
            if (league.get("id") instanceof Number id)
                out.add(new LeagueRef(id.intValue(), str(league.get("name")), str(league.get("type")), str(country.get("name")), current));
        }
        return out;
    }

    public List<Fixture> teamFixtures(int teamId, int season, LocalDate from, LocalDate to) {
        return fixtures(Map.of("team", teamId, "season", season, "from", from.toString(), "to", to.toString()));
    }

    public List<Fixture> leagueFixtures(int leagueId, int season, LocalDate from, LocalDate to) {
        return fixtures(Map.of("league", leagueId, "season", season, "from", from.toString(), "to", to.toString()));
    }

    private List<Fixture> fixtures(Map<String, ?> params) {
        Map<?, ?> body = get("/fixtures", params);
        List<Fixture> out = new ArrayList<>();
        for (Object row : list(body)) {
            Map<?, ?> r = map(row);
            Map<?, ?> fix = map(r.get("fixture"));
            Map<?, ?> league = map(r.get("league"));
            Map<?, ?> teams = map(r.get("teams"));
            Map<?, ?> home = map(teams.get("home"));
            Map<?, ?> away = map(teams.get("away"));
            Map<?, ?> goals = map(r.get("goals"));
            Map<?, ?> status = map(fix.get("status"));
            Map<?, ?> venue = map(fix.get("venue"));
            if (!(fix.get("id") instanceof Number id)) continue;
            OffsetDateTime date = fix.get("date") instanceof String s && !s.isBlank() ? OffsetDateTime.parse(s) : null;
            out.add(new Fixture(id.longValue(), str(league.get("name")),
                    league.get("season") instanceof Number n ? n.intValue() : null,
                    str(home.get("name")), str(away.get("name")), date,
                    str(venue.get("name")), str(status.get("short")), str(league.get("round")),
                    goals.get("home") instanceof Number hg ? hg.intValue() : null,
                    goals.get("away") instanceof Number ag ? ag.intValue() : null));
        }
        return out;
    }

    private Map<?, ?> get(String path, Map<String, ?> params) {
        if (apiKey == null || apiKey.isBlank())
            throw new ExternalServiceException("Configure SOCCER_API_KEY para consultar jogos.");
        try {
            Map<?, ?> body = client.get().uri(b -> {
                var u = b.path(path);
                params.forEach((k, v) -> { if (v != null && !String.valueOf(v).isBlank()) u.queryParam(k, v); });
                return u.build();
            }).header("x-apisports-key", apiKey).retrieve().body(Map.class);
            if (body == null) throw new ExternalServiceException("API-Football retornou resposta vazia.");
            Object errors = body.get("errors");
            if (errors instanceof Map<?, ?> m && !m.isEmpty())
                throw new ExternalServiceException("API-Football: " + m.values().iterator().next());
            if (errors instanceof List<?> l && !l.isEmpty())
                throw new ExternalServiceException("API-Football: " + l.get(0));
            return body;
        } catch (HttpStatusCodeException e) {
            int status = e.getStatusCode().value();
            if (status == 401 || status == 403) throw new ExternalServiceException("Chave SOCCER_API_KEY inválida ou sem acesso.", e);
            if (status == 429) throw new ExternalServiceException("Cota diária da API-Football esgotada; tente mais tarde.", e);
            throw new ExternalServiceException("Falha ao consultar API-Football.", e);
        } catch (RestClientException e) {
            throw new ExternalServiceException("Falha ao consultar API-Football.", e);
        }
    }

    // API-Football aceita apenas letras/números/espaços no search; removemos acentos e pontuação.
    private static String sanitizeSearch(String name) {
        if (name == null) return "";
        String n = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        n = n.replaceAll("[^A-Za-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
        return n;
    }

    private static List<?> list(Map<?, ?> body) { return body.get("response") instanceof List<?> l ? l : List.of(); }
    private static Map<?, ?> map(Object o) { return o instanceof Map<?, ?> m ? m : Map.of(); }
    private static String str(Object o) { return o instanceof String s ? s : null; }
}
