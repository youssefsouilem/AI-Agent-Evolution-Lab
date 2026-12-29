package tn.esprit.mission.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import tn.esprit.mission.dto.WorkflowRequest;
import tn.esprit.mission.service.AutomaticWorkflowService;

@RestController
@RequestMapping("/api/missions/{id}/proposals")
public class AutomaticWorkflowController {
    public record Turn(@NotBlank @Pattern(regexp="user|assistant") String role,@NotBlank @Size(max=4000) String content) {}
    public record Request(@NotBlank @Size(max=4000) String instruction,@NotNull @Valid WorkflowRequest canvas,
                          @Size(max=12) java.util.List<@Valid Turn> history) {}
    private final AutomaticWorkflowService service;
    public AutomaticWorkflowController(AutomaticWorkflowService service) {this.service=service;}
    @PostMapping public JsonNode propose(@PathVariable Long id,@Valid @RequestBody Request request) {
        var history=request.history()==null ? java.util.List.<java.util.Map<String,String>>of()
            : request.history().stream().map(turn -> java.util.Map.of("role",turn.role(),"content",turn.content())).toList();
        return service.propose(id,request.instruction(),request.canvas(),history);
    }
    @PostMapping("/{proposalId}/apply") public JsonNode apply(@PathVariable Long id,@PathVariable String proposalId) {
        return service.apply(id,proposalId);
    }
}
