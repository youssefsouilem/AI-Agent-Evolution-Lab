package tn.esprit.evolutionlab.m5.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.esprit.evolutionlab.m5.domain.OutboxEvent;
import tn.esprit.evolutionlab.m5.repo.OutboxRepository;
import tn.esprit.evolutionlab.m5.security.CurrentUser;
import tn.esprit.evolutionlab.m5.service.HealthService;
import tn.esprit.evolutionlab.m5.service.StudyService;

import java.util.List;
import java.util.Map;

/** API de M5 : /api/optimizations (contrat, section 7). */
@RestController
@RequestMapping("/api/optimizations")
@Tag(name = "Optimisations", description = "CRUD des optimisations, résultats et actions")
public class OptimizationController {
    private final StudyService service;
    private final HealthService health;
    private final OutboxRepository outbox;

    public OptimizationController(StudyService service, HealthService health, OutboxRepository outbox) {
        this.service = service;
        this.health = health;
        this.outbox = outbox;
    }

    // ----- catalogue des réglages (via M1)
    @Operation(summary = "Réglages optimisables d'une version d'agent (lus dans M1 avec Feign)")
    @GetMapping("/parameters")
    public List<Map<String, Object>> parameters(@RequestParam long agentId, @RequestParam long versionId) {
        return service.parameters(agentId, versionId);
    }

    // ----- CRUD
    @Operation(summary = "Créer une optimisation (elle démarre automatiquement)")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> create(@RequestBody StudyRequest body, Authentication auth) {
        return service.create(body, CurrentUser.from(auth));
    }

    @Operation(summary = "Lister les optimisations (l'utilisateur ne voit que les siennes, l'admin voit tout)")
    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) String status, @RequestParam(required = false) String q,
                                    @RequestParam(defaultValue = "false") boolean mine,
                                    @RequestParam(defaultValue = "false") boolean needsAttention,
                                    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
                                    Authentication auth) {
        return service.list(CurrentUser.from(auth), status, q, mine, needsAttention, page, size);
    }

    @Operation(summary = "Détail d'une optimisation")
    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable long id, Authentication auth) {
        return service.get(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Modifier une optimisation (seulement avant son démarrage)")
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable long id, @RequestBody StudyRequest body, Authentication auth) {
        return service.update(id, body, CurrentUser.from(auth));
    }

    @Operation(summary = "Renommer une optimisation")
    @PatchMapping("/{id}")
    public Map<String, Object> rename(@PathVariable long id, @RequestBody Map<String, String> body, Authentication auth) {
        return service.rename(id, body.get("name"), CurrentUser.from(auth));
    }

    @Operation(summary = "Supprimer une optimisation terminée, annulée ou en échec")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Authentication auth) {
        service.delete(id, CurrentUser.from(auth));
    }

    // ----- résultats
    @Operation(summary = "Essais réalisés")
    @GetMapping("/{id}/trials")
    public Map<String, Object> trials(@PathVariable long id, @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size, Authentication auth) {
        return service.trials(id, CurrentUser.from(auth), page, size);
    }

    @Operation(summary = "Meilleure configuration trouvée")
    @GetMapping("/{id}/best")
    public Map<String, Object> best(@PathVariable long id, Authentication auth) {
        return service.best(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Importance de chaque réglage")
    @GetMapping("/{id}/importance")
    public List<Map<String, Object>> importance(@PathVariable long id, Authentication auth) {
        return service.importance(id, CurrentUser.from(auth));
    }

    // ----- actions
    @Operation(summary = "Appliquer le meilleur réglage : crée une version dans M1 (Feign), activation en option")
    @PostMapping("/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> apply(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body, Authentication auth) {
        boolean activate = body != null && Boolean.TRUE.equals(body.get("activate"));
        return service.apply(id, activate, CurrentUser.from(auth));
    }

    @Operation(summary = "Annuler une optimisation en cours (arrête aussi le test chez M4)")
    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(@PathVariable long id, Authentication auth) {
        return service.cancel(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Relancer une optimisation en échec")
    @PostMapping("/{id}/restart")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> restart(@PathVariable long id, Authentication auth) {
        return service.restart(id, CurrentUser.from(auth));
    }

    // ----- administrateur uniquement
    @Operation(summary = "Statistiques globales (ADMIN)")
    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> stats() { return service.stats(); }

    @Operation(summary = "État des services liés à M5 (ADMIN)")
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> health() { return health.report(); }

    @Operation(summary = "Derniers événements RabbitMQ envoyés (ADMIN)")
    @GetMapping("/outbox")
    @PreAuthorize("hasRole('ADMIN')")
    public List<OutboxEvent> outbox(@RequestParam(defaultValue = "50") int size) {
        return outbox.findAllByOrderByIdDesc(PageRequest.of(0, Math.min(Math.max(size, 1), 200)));
    }
}
