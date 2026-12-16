package br.ufrn.dimap.siglab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para transferência de dados de Grupo de Torcedores nas requisições da API REST.
 *
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FanGroupDTO {

    /**
     * Identificador em texto do grupo de torcedores.
     */
    @NotBlank(message = "O group_id é obrigatório")
    private String group_id;

    /**
     * Nome do grupo de torcedores.
     */
    @NotBlank(message = "O nome é obrigatório")
    private String name;

    /**
     * Array de times e ligas que definem o grupo de torcedores.
     */
    private String[] topics;
}
