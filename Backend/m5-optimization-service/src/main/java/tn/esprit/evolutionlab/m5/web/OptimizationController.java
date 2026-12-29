package tn.esprit.evolutionlab.m5.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.esprit.evolutionlab.m5.security.CurrentUser;
import tn.esprit.evolutionlab.m5.service.HealthService;
import tn.esprit.evolutionlab.m5.service.OutboxService;
import tn.esprit.evolutionlab.m5.service.StudyService;
import tn.esprit.evolutionlab.m5.web.dto.*;

import java.util.List;

/**
 * API de M5 : /api/optimizations (contrat, section 7).
 * Le contrôleur reçoit la demande et renvoie un DTO ; les règles métier sont dans StudyService.
 * Les réponses d'erreur (ref = "NotFound"...) sont décrites une seule fois, dans OpenApiConfig.
 */
@RestController
@RequestMapping(value = "/api/optimizations", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Optimisations", description = "CRUD des optimisations, résultats et actions")
@ApiResponse(responseCode = "401", ref = "Unauthorized")
@ApiResponse(responseCode = "403", ref = "Forbidden")
public class OptimizationController {
    private final StudyService service;
    private final HealthService health;
    private final OutboxService outbox;

    public OptimizationController(StudyService service, HealthService health, OutboxService outbox) {
        this.service = service;
        this.health = health;
        this.outbox = outbox;
    }

    // ----- catalogue des réglages (via M1)
    @Operation(summary = "Réglages optimisables d'une version d'agent (lus dans M1 avec Feign)")
    @ApiResponse(responseCode = "200", description = "Liste des réglages")
    @ApiResponse(responseCode = "400", ref = "BadRequest")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
    @GetMapping("/parameters")
    public List<ParameterResponse> parameters(@Parameter(description = "Agent (dans M1)", example = "1") @RequestParam long agentId,
                                              @Parameter(description = "Version de l'agent (dans M1)", example = "3") @RequestParam long versionId) {
        return service.parameters(agentId, versionId);
    }

    // ----- CRUD
    @Operation(summary = "Créer une optimisation (elle démarre automatiquement)")
    @ApiResponse(responseCode = "202", description = "Optimisation acceptée : elle sera lancée en arrière-plan")
    @ApiResponse(responseCode = "400", ref = "BadRequest")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public StudyStatusResponse create(@RequestBody StudyRequest body, Authentication auth) {
        return service.create(body, CurrentUser.from(auth));
    }

    @Operation(summary = "Lister les optimisations (l'utilisateur ne voit que les siennes, l'admin voit tout)")
    @ApiResponse(responseCode = "200", description = "Une page d'optimisations")
    @ApiResponse(responseCode = "400", ref = "BadRequest")
    @GetMapping
    public PageResponse<StudyResponse> list(
            @Parameter(description = "PENDING, RUNNING, COMPLETED, FAILED ou CANCELLED") @RequestParam(required = false) String status,
            @Parameter(description = "Recherche dans le nom, l'agent ou le propriétaire") @RequestParam(required = false) String q,
            @Parameter(description = "Admin : seulement mes optimisations") @RequestParam(defaultValue = "false") boolean mine,
            @Parameter(description = "Seulement celles qui ont un problème") @RequestParam(defaultValue = "false") boolean needsAttention,
            @Parameter(description = "Numéro de la page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Éléments par page (200 maximum)") @RequestParam(defaultValue = "10") int size,
            Authentication auth) {
        return service.list(CurrentUser.from(auth), status, q, mine, needsAttention, page, size);
    }

    @Operation(summary = "Détail d'une optimisation")
    @ApiResponse(responseCode = "200", description = "Optimisation trouvée")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @GetMapping("/{id}")
    public StudyResponse get(@PathVariable long id, Authentication auth) {
        return service.get(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Modifier une optimisation (seulement avant son démarrage)")
    @ApiResponse(responseCode = "200", description = "Optimisation modifiée")
    @ApiResponse(responseCode = "400", ref = "BadRequest")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
    @PutMapping("/{id}")
    public StudyStatusResponse update(@PathVariable long id, @RequestBody StudyRequest body, Authentication auth) {
        return service.update(id, body, CurrentUser.from(auth));
    }

    @Operation(summary = "Renommer une optimisation")
    @ApiResponse(responseCode = "200", description = "Nom modifié")
    @ApiResponse(responseCode = "400", ref = "BadRequest")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @PatchMapping("/{id}")
    public RenameResponse rename(@PathVariable long id, @RequestBody RenameRequest body, Authentication auth) {
        return service.rename(id, body.name(), CurrentUser.from(auth));
    }

    @Operation(summary = "Supprimer une optimisation terminée, annulée ou en échec")
    @ApiResponse(responseCode = "204", description = "Optimisation supprimée")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Authentication auth) {
        service.delete(id, CurrentUser.from(auth));
    }

    // ----- résultats
    @Operation(summary = "Essais réalisés (du plus récent au plus ancien)")
    @ApiResponse(responseCode = "200", description = "Une page d'essais")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @GetMapping("/{id}/trials")
    public PageResponse<TrialResponse> trials(@PathVariable long id,
                                              @Parameter(description = "Numéro de la page (commence à 0)") @RequestParam(defaultValue = "0") int page,
                                              @Parameter(description = "Éléments par page (200 maximum)") @RequestParam(defaultValue = "50") int size,
                                              Authentication auth) {
        return service.trials(id, CurrentUser.from(auth), page, size);
    }

    @Operation(summary = "Meilleure configuration trouvée")
    @ApiResponse(responseCode = "200", description = "Meilleurs réglages et scores")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @GetMapping("/{id}/best")
    public BestConfigurationResponse best(@PathVariable long id, Authentication auth) {
        return service.best(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Importance de chaque réglage (il faut au moins 10 essais)")
    @ApiResponse(responseCode = "200", description = "Réglages, du plus important au moins important")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
    @GetMapping("/{id}/importance")
    public List<ImportanceResponse> importance(@PathVariable long id, Authentication auth) {
        return service.importance(id, CurrentUser.from(auth));
    }

    // ----- actions
    @Operation(summary = "Appliquer le meilleur réglage : crée une version dans M1 (Feign), activation en option")
    @ApiResponse(responseCode = "201", description = "Version créée dans M1")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @ApiResponse(responseCode = "503", ref = "ServiceUnavailable")
    @PostMapping("/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplyResponse apply(@PathVariable long id, @RequestBody(required = false) ApplyRequest body, Authentication auth) {
        boolean activate = body != null && Boolean.TRUE.equals(body.activate());
        return service.apply(id, activate, CurrentUser.from(auth));
    }

    @Operation(summary = "Annuler une optimisation en cours (arrête aussi le test chez M4)")
    @ApiResponse(responseCode = "200", description = "Optimisation annulée")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @PostMapping("/{id}/cancel")
    public StudyStatusResponse cancel(@PathVariable long id, Authentication auth) {
        return service.cancel(id, CurrentUser.from(auth));
    }

    @Operation(summary = "Relancer une optimisation en échec")
    @ApiResponse(responseCode = "202", description = "Relance acceptée")
    @ApiResponse(responseCode = "404", ref = "NotFound")
    @ApiResponse(responseCode = "409", ref = "Conflict")
    @PostMapping("/{id}/restart")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public StudyStatusResponse restart(@PathVariable long id, Authentication auth) {
        return service.restart(id, CurrentUser.from(auth));
    }

    // ----- administrateur uniquement
    @Operation(summary = "Statistiques globales (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Nombre d'optimisations par statut")
    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public StatsResponse stats() { return service.stats(); }

    @Operation(summary = "État des services liés à M5 (ADMIN)")
    @ApiResponse(responseCode = "200", description = "État de chaque service")
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public HealthResponse health() { return health.report(); }

    @Operation(summary = "Derniers événements RabbitMQ envoyés (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Événements, du plus récent au plus ancien")
    @GetMapping("/outbox")
    @PreAuthorize("hasRole('ADMIN')")
    public List<EventResponse> outbox(@Parameter(description = "Nombre d'événements (200 maximum)") @RequestParam(defaultValue = "50") int size) {
        return outbox.latest(size);
    }
}
