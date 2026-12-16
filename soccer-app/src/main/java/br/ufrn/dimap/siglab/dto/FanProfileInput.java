package br.ufrn.dimap.siglab.dto;

import java.util.LinkedHashMap;
import java.util.Map;

final class FanProfileInput {
    private FanProfileInput() {}

    static Map<String, Object> attributes(Map<String, Object> profile, String favoriteTeam,
                                          String[] followedTeams, String[] followedLeagues) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (favoriteTeam != null) values.put("favorite_team", favoriteTeam);
        if (followedTeams != null) values.put("followed_teams", followedTeams);
        if (followedLeagues != null) values.put("followed_leagues", followedLeagues);
        if (profile != null) values.putAll(profile);
        return values;
    }
}
