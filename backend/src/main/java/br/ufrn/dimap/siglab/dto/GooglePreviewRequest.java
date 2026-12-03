package br.ufrn.dimap.siglab.dto;

import jakarta.validation.constraints.NotBlank;

public record GooglePreviewRequest(@NotBlank String credential) {}
