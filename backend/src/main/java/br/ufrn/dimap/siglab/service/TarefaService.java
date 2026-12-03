package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.dto.CreateTarefaRequestDTO;
import br.ufrn.dimap.siglab.dto.MoveTarefaRequestDTO;
import br.ufrn.dimap.siglab.dto.UpdateTarefaRequestDTO;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.model.Coluna;
import br.ufrn.dimap.siglab.model.Tarefa;
import br.ufrn.dimap.siglab.repository.ColunaRepository;
import br.ufrn.dimap.siglab.repository.ResearchGroupRepository;
import br.ufrn.dimap.siglab.repository.TarefaRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TarefaService {

    private final TarefaRepository tarefaRepository;
    private final ColunaRepository colunaRepository;
    private final ResearchGroupRepository researchGroupRepository;
    private final UserRepository userRepository;
    private final ResearchProfileDefinition research;

    public TarefaService(TarefaRepository tarefaRepository,
                         ColunaRepository colunaRepository,
                         ResearchGroupRepository researchGroupRepository,
                         UserRepository userRepository,
                         ResearchProfileDefinition research) {
        this.tarefaRepository = tarefaRepository;
        this.colunaRepository = colunaRepository;
        this.researchGroupRepository = researchGroupRepository;
        this.userRepository = userRepository;
        this.research = research;
    }

    @Transactional
    public Tarefa criar(String idGrupo, Long creatorId, CreateTarefaRequestDTO request) {
        validarGrupo(idGrupo);
        buscarColunaDoGrupo(request.getIdColuna(), idGrupo);
        validarMembro(creatorId, idGrupo, "criador");
        validarResponsavel(request.getIdAtribuidoA(), idGrupo);

        Tarefa tarefa = Tarefa.builder()
                .idGrupo(idGrupo)
                .idCriadoPor(creatorId)
                .idAtribuidoA(request.getIdAtribuidoA())
                .idColuna(request.getIdColuna())
                .titulo(request.getTitulo().trim())
                .descricao(request.getDescricao())
                .tags(request.getTags())
                .build();

        return tarefaRepository.save(tarefa);
    }

    @Transactional
    public Tarefa atualizar(String idGrupo, Long tarefaId, UpdateTarefaRequestDTO request) {
        Tarefa tarefa = buscarTarefaDoGrupo(tarefaId, idGrupo);
        validarResponsavel(request.getIdAtribuidoA(), idGrupo);

        tarefa.setTitulo(request.getTitulo().trim());
        tarefa.setDescricao(request.getDescricao());
        tarefa.setTags(request.getTags());
        tarefa.setIdAtribuidoA(request.getIdAtribuidoA());
        return tarefaRepository.save(tarefa);
    }

    @Transactional
    public Tarefa mover(String idGrupo, Long tarefaId, MoveTarefaRequestDTO request) {
        Tarefa tarefa = buscarTarefaDoGrupo(tarefaId, idGrupo);
        Coluna destino = buscarColunaDoGrupo(request.getIdColunaDestino(), idGrupo);
        tarefa.setIdColuna(destino.getId());
        return tarefaRepository.save(tarefa);
    }

    @Transactional
    public void excluir(String idGrupo, Long tarefaId) {
        tarefaRepository.delete(buscarTarefaDoGrupo(tarefaId, idGrupo));
    }

    private void validarGrupo(String idGrupo) {
        if (!researchGroupRepository.existsById(idGrupo)) {
            throw new ResourceNotFoundException(
                    "Grupo de pesquisa nao encontrado com o ID: " + idGrupo);
        }
    }

    private Tarefa buscarTarefaDoGrupo(Long tarefaId, String idGrupo) {
        Tarefa tarefa = tarefaRepository.findById(tarefaId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tarefa nao encontrada com o ID: " + tarefaId));
        if (!idGrupo.equals(tarefa.getIdGrupo())) {
            throw new IllegalArgumentException(
                    "A tarefa nao pertence ao grupo informado");
        }
        return tarefa;
    }

    private Coluna buscarColunaDoGrupo(Long colunaId, String idGrupo) {
        if (colunaId == null) {
            throw new IllegalArgumentException("O id da coluna e obrigatorio");
        }
        Coluna coluna = colunaRepository.findById(colunaId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Coluna nao encontrada com o ID: " + colunaId));
        if (!idGrupo.equals(coluna.getIdGrupoPesquisa())) {
            throw new IllegalArgumentException(
                    "A coluna informada nao pertence ao grupo: " + idGrupo);
        }
        return coluna;
    }

    private void validarResponsavel(Long userId, String idGrupo) {
        if (userId != null) {
            validarMembro(userId, idGrupo, "responsavel");
        }
    }

    private void validarMembro(Long userId, String idGrupo, String papel) {
        if (userId == null) {
            throw new IllegalArgumentException("O id do " + papel + " e obrigatorio");
        }
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException(
                    "Usuario nao encontrado com o ID: " + userId);
        }
        if (!research.isMember(userId, idGrupo)) {
            throw new IllegalArgumentException(
                    "O usuario informado nao pertence ao grupo: " + idGrupo);
        }
    }
}
