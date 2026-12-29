package tn.esprit.agentservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record AgentConversationRequest(
    @NotBlank @Size(max=2000) String message,
    @NotBlank @Size(max=100) String provider,
    @NotBlank @Size(max=100) String model,
    @NotNull @Valid Draft draft,
    @NotNull @Size(max=12) List<@Valid Turn> history
) {
    public record Turn(@NotBlank @Pattern(regexp="user|assistant") String role,
                       @NotBlank @Size(max=4000) String content) {}
    public record Draft(@NotBlank @Size(max=255) String name,
                        @Size(max=255) String description,
                        @Size(max=10000) String systemPrompt,
                        @NotNull @Valid ConfigurationDto configuration) {}
}
