package br.ufrn.dimap.siglab.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest(@NotBlank String credential, Map<String, Object> profile) {}
