package tn.esprit.evolutionlab.m5.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.evolutionlab.m5.domain.OutboxEvent;

import java.time.Instant;
import java.util.Map;

/** Un événement envoyé (ou à envoyer) à M7 par RabbitMQ (administrateur). */
@Schema(description = "Un événement envoyé à M7 par RabbitMQ")
public record EventResponse(
        @Schema(example = "57") Long id,
        @Schema(example = "OPTIMIZATION_CREATED") String eventType,
        @Schema(description = "Contenu de l'événement", example = "{\"studyId\": 12, \"agentId\": 1}") Map<String, Object> payload,
        @Schema(description = "PENDING = pas encore envoyé, SENT = envoyé", example = "SENT") String status,
        @Schema(description = "Nombre d'envois ratés", example = "0") int attempts,
        @Schema(example = "2026-12-28T10:15:30Z") Instant createdAt,
        @Schema(example = "2026-12-28T10:15:34Z") Instant sentAt) {

    public static EventResponse of(OutboxEvent e) {
        return new EventResponse(e.id, e.eventType, e.payload, e.status, e.attempts, e.createdAt, e.sentAt);
    }
}
