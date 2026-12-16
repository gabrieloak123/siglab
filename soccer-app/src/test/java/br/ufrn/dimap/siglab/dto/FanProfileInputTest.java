package br.ufrn.dimap.siglab.dto;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FanProfileInputTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void acceptsLegacyRegistrationAndUsesCanonicalValuesWhenBothArePresent() {
        var request = json.readValue("""
                {"name":"Ana","email":"ana@example.org","password":"fixed-password",
                 "favoriteTeam":"Vasco","followedTeams":["Bahia"],
                 "profile":{"favorite_team":"Sport"}}
                """, RegistrationRequest.class);
        assertEquals("Sport", request.profileAttributes().get("favorite_team"));
        assertArrayEquals(new String[]{"Bahia"}, (String[]) request.profileAttributes().get("followed_teams"));
        assertFalse(request.profileAttributes().containsKey("followed_leagues"));
    }

    @Test
    void keepsOmissionDistinctFromAnExplicitEmptyList() {
        var request = json.readValue("""
                {"name":"Ana","email":"ana@example.org","profile":{"followed_leagues":[]}}
                """, UpdateUserRequest.class);
        assertEquals(Map.of("followed_leagues", List.of()), request.profileAttributes());
    }
}
