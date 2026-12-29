package tn.esprit.evolutionlab.m5.client.dto;

/** Benchmark reçu de M4 (GET /api/benchmarks). status : Brouillon, Prêt ou Validé. */
public record BenchmarkDTO(Long id, String name, String version, String status) {}
