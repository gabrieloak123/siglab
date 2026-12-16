package br.ufrn.dimap.siglab.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Conta genérica do framework.
 *
 * Não conhece o domínio de futebol (times, ligas, grupos ou perfil de torcedor).
 * Esses dados pertencem a implementações de UserProfileDefinition.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(accessMode = Schema.AccessMode.READ_ONLY, description = "ID auto-incremental gerado pelo banco de dados")
    private Long id;

    @NotBlank
    @Email
    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @NotBlank
    @Column(name = "password", nullable = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @NotBlank
    @Column(name = "name", nullable = false)
    private String name;

    @JsonIgnore
    @Column(name = "google_subject", unique = true)
    private String googleSubject;

    @Column(name = "verification_level", nullable = false)
    @Builder.Default
    private String verificationLevel = "NAO_VERIFICADO";

    @Column(name = "institutional_domain")
    private String institutionalDomain;
}
