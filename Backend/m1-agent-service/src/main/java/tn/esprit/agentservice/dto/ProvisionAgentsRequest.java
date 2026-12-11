package tn.esprit.agentservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public record ProvisionAgentsRequest(
    @NotNull UUID proposalId,
    @NotEmpty @Size(max = 10) List<@NotNull @Valid Blueprint> agents
) {
    public record Blueprint(
        @NotBlank @Pattern(regexp="[a-z][a-z0-9_-]{0,49}") String key,
        @NotBlank @Size(max=160) String name,
        @NotBlank @Size(max=255) String description,
        @NotBlank @Size(max=4000) String systemPrompt,
        @NotBlank @Size(max=100) String provider,
        @NotBlank @Size(max=100) String model
    ) {}
}
