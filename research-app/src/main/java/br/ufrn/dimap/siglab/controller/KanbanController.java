package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.CreateTarefaRequestDTO;
import br.ufrn.dimap.siglab.dto.MoveTarefaRequestDTO;
import br.ufrn.dimap.siglab.dto.UpdateTarefaRequestDTO;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.model.Estado;
import br.ufrn.dimap.siglab.model.Tarefa;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import br.ufrn.dimap.siglab.service.EstadoService;
import br.ufrn.dimap.siglab.service.SessionUser;
import br.ufrn.dimap.siglab.service.TarefaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/research-groups/{groupId}")
@CrossOrigin(origins = "*")
public class KanbanController {

    private final EstadoService estadoService;
    private final TarefaService tarefaService;
    private final SessionUser sessionUser;
    private final ResearchProfileDefinition research;

    public KanbanController(EstadoService estadoService, TarefaService tarefaService, SessionUser sessionUser,
                            ResearchProfileDefinition research) {
        this.estadoService = estadoService;
        this.tarefaService = tarefaService;
        this.sessionUser = sessionUser;
        this.research = research;
    }

    private User requireMember(String groupId, HttpServletRequest request) {
        User user = sessionUser.require(request);
        if (!research.isMember(user.getId(), groupId))
            throw new AccessDeniedException("Apenas membros podem acessar o quadro do grupo.");
        return user;
    }

    @GetMapping("/board")
    public ResponseEntity<Estado> buscarEstado(@PathVariable String groupId, HttpServletRequest request) {
        requireMember(groupId, request);
        return ResponseEntity.ok(estadoService.buscarPorGrupo(groupId));
    }

    @PostMapping("/tasks")
    public ResponseEntity<Tarefa> criarTarefa(
            @PathVariable String groupId,
            @Valid @RequestBody CreateTarefaRequestDTO request, HttpServletRequest servletRequest) {
        User user = requireMember(groupId, servletRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tarefaService.criar(groupId, user.getId(), request));
    }

    @PutMapping("/tasks/{taskId}")
    public ResponseEntity<Tarefa> atualizarTarefa(
            @PathVariable String groupId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTarefaRequestDTO request, HttpServletRequest servletRequest) {
        requireMember(groupId, servletRequest);
        return ResponseEntity.ok(tarefaService.atualizar(groupId, taskId, request));
    }

    @PatchMapping("/tasks/{taskId}/column")
    public ResponseEntity<Tarefa> moverTarefa(
            @PathVariable String groupId,
            @PathVariable Long taskId,
            @Valid @RequestBody MoveTarefaRequestDTO request, HttpServletRequest servletRequest) {
        requireMember(groupId, servletRequest);
        return ResponseEntity.ok(tarefaService.mover(groupId, taskId, request));
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> excluirTarefa(
            @PathVariable String groupId,
            @PathVariable Long taskId, HttpServletRequest servletRequest) {
        requireMember(groupId, servletRequest);
        tarefaService.excluir(groupId, taskId);
        return ResponseEntity.noContent().build();
    }
}
