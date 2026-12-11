package tn.esprit.evolutionlab.m5.client.dto;

import java.util.Map;

/** Corps envoyé à M1 pour créer une nouvelle version (non activée) avec la meilleure configuration. */
public record CreateVersionRequest(Long basedOnVersionId, String source, Long studyId, Map<String, Object> params) {}
