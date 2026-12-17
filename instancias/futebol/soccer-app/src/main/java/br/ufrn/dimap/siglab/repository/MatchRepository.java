package br.ufrn.dimap.siglab.repository;

import br.ufrn.dimap.siglab.integration.FootballApiClient.Fixture;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class MatchRepository {
    public record StoredMatch(long id, String leagueName, Integer season, String homeTeam, String awayTeam,
                              OffsetDateTime matchDate, String venue, String status, String round,
                              Integer homeGoals, Integer awayGoals, double distance) {}
    private final JdbcTemplate jdbc;
    public MatchRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<LocalDateTime> refreshedAt(String subject) {
        return jdbc.query("SELECT refreshed_at FROM match_subject_refresh WHERE subject=?",
                rs -> rs.next() ? Optional.of(rs.getTimestamp(1).toLocalDateTime()) : Optional.empty(), subject);
    }

    public void upsert(Fixture f, float[] vector) {
        jdbc.update("""
            INSERT INTO matches(id, league_name, league_season, home_team, away_team, match_date, venue, status, round, home_goals, away_goals)
            VALUES (?,?,?,?,?,?,?,?,?,?,?)
            ON CONFLICT (id) DO UPDATE SET league_name=EXCLUDED.league_name, league_season=EXCLUDED.league_season,
              home_team=EXCLUDED.home_team, away_team=EXCLUDED.away_team, match_date=EXCLUDED.match_date,
              venue=EXCLUDED.venue, status=EXCLUDED.status, round=EXCLUDED.round,
              home_goals=EXCLUDED.home_goals, away_goals=EXCLUDED.away_goals
            """, f.id(), f.leagueName(), f.season(), f.homeTeam(), f.awayTeam(), f.date(), f.venue(), f.status(), f.round(), f.homeGoals(), f.awayGoals());
        jdbc.update("""
            INSERT INTO match_vectors(match_id, embedding) VALUES (?, ?::vector)
            ON CONFLICT (match_id) DO UPDATE SET embedding=EXCLUDED.embedding
            """, f.id(), VectorRepository.literal(vector));
    }

    public void markRefreshed(String subject, LocalDateTime when) {
        jdbc.update("""
            INSERT INTO match_subject_refresh(subject, refreshed_at) VALUES (?, ?)
            ON CONFLICT (subject) DO UPDATE SET refreshed_at=EXCLUDED.refreshed_at
            """, subject, when);
    }

    public List<StoredMatch> ranked(float[] profile, OffsetDateTime from, OffsetDateTime to, int limit) {
        return jdbc.query("""
            SELECT m.id, m.league_name, m.league_season, m.home_team, m.away_team, m.match_date, m.venue, m.status, m.round,
                   m.home_goals, m.away_goals, (v.embedding <=> ?::vector) AS distance
            FROM matches m JOIN match_vectors v ON v.match_id = m.id
            WHERE m.match_date >= ? AND m.match_date < ?
            ORDER BY distance ASC, m.match_date ASC
            LIMIT ?
            """, (rs, i) -> new StoredMatch(rs.getLong("id"), rs.getString("league_name"), (Integer) rs.getObject("league_season"),
                    rs.getString("home_team"), rs.getString("away_team"), rs.getObject("match_date", OffsetDateTime.class),
                    rs.getString("venue"), rs.getString("status"), rs.getString("round"),
                    (Integer) rs.getObject("home_goals"), (Integer) rs.getObject("away_goals"), rs.getDouble("distance")),
            VectorRepository.literal(profile), from, to, limit);
    }
}
