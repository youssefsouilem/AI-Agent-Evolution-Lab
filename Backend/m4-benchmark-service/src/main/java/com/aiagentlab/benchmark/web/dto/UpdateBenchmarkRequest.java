package com.aiagentlab.benchmark.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Modification d'un benchmark : tous les champs sont facultatifs, seuls ceux envoyés changent.
 * Le type (manuel / assisté) et l'état ne se modifient pas ici.
 */
public record UpdateBenchmarkRequest(
        @Size(min = 1, max = 255) String name,
        @Size(max = 500) String description,
        @Min(0) @Max(100) Integer weightSuccess,
        @Min(0) @Max(100) Integer weightLatency,
        @Min(0) @Max(100) Integer weightCost) {
}
