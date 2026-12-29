package tn.esprit.evolutionlab.m5.service;

import org.springframework.stereotype.Component;
import tn.esprit.evolutionlab.m5.web.ApiException;
import tn.esprit.evolutionlab.m5.web.StudyRequest;

import java.util.*;

/** Valide une demande de création / modification et normalise le champ searchSpace (contrat 7.2). */
@Component
public class StudyValidator {
    public static final Set<String> OBJECTIVES = Set.of("QUALITY", "QUALITY_COST", "QUALITY_SPEED");
    public static final Set<String> STOP_MODES = Set.of("AUTO", "PATIENCE", "OFF");

    /** Résultat : demande avec valeurs par défaut + espace de recherche normalisé. */
    public record Clean(String name, int maxTrials, String objective, int repeats, int minSafety, String stopMode,
                        Integer patience, int maxMinutes, Long maxTokens, String sampler, Long seed,
                        Map<String, Object> searchSpace) {}

    @SuppressWarnings("unchecked")
    public Clean validate(StudyRequest r, List<Map<String, Object>> catalog) {
        Map<String, String> f = new LinkedHashMap<>();
        String name = r.name() == null ? "" : r.name().trim();
        if (name.isEmpty()) f.put("name", "Donnez un nom à cette étude.");
        else if (name.length() > 80) f.put("name", "80 caractères maximum.");

        int maxTrials = r.maxTrials() == null ? 30 : r.maxTrials();
        if (maxTrials < 5 || maxTrials > 100) f.put("maxTrials", "Choisissez entre 5 et 100 essais.");
        int repeats = r.repeatsPerTrial() == null ? 2 : r.repeatsPerTrial();
        if (repeats < 1 || repeats > 5) f.put("repeatsPerTrial", "Choisissez entre 1 et 5 tests par essai.");
        int safety = r.minSafetyScore() == null ? 90 : r.minSafetyScore();
        if (safety < 0 || safety > 100) f.put("minSafetyScore", "Choisissez un score entre 0 et 100.");
        int minutes = r.maxDurationMinutes() == null ? 120 : r.maxDurationMinutes();
        if (minutes < 10 || minutes > 480) f.put("maxDurationMinutes", "Choisissez entre 10 et 480 minutes.");
        if (r.maxTotalTokens() != null && r.maxTotalTokens() <= 0) f.put("maxTotalTokens", "Doit être positif.");
        String objective = r.objective() == null ? "QUALITY_COST" : r.objective();
        if (!OBJECTIVES.contains(objective)) f.put("objective", "Objectif inconnu.");
        String sampler = r.sampler() == null ? "TPE" : r.sampler();
        if (!sampler.equals("TPE") && !sampler.equals("RANDOM")) f.put("sampler", "Méthode inconnue.");

        String stopMode = r.earlyStop() == null || r.earlyStop().mode() == null ? "AUTO" : r.earlyStop().mode();
        Integer patience = r.earlyStop() == null ? null : r.earlyStop().patience();
        if (!STOP_MODES.contains(stopMode)) f.put("earlyStop", "Mode d'arrêt inconnu.");
        else if (stopMode.equals("PATIENCE") && (patience == null || patience < 3 || patience > 20)) f.put("patience", "Choisissez entre 3 et 20 essais.");
        if (!stopMode.equals("PATIENCE")) patience = null;

        Map<String, Object> space = new LinkedHashMap<>();
        if (r.searchSpace() == null || r.searchSpace().isEmpty()) {
            f.put("searchSpace", "Activez au moins un réglage à optimiser.");
        } else {
            for (var e : r.searchSpace().entrySet()) {
                String key = e.getKey();
                String fk = "searchSpace." + key;
                Map<String, Object> spec = catalog.stream().filter(c -> key.equals(c.get("name"))).findFirst().orElse(null);
                if (spec == null) { f.put(fk, "Réglage inconnu."); continue; }
                String type = String.valueOf(spec.get("type"));
                Map<String, Object> sp = e.getValue() == null ? Map.of() : e.getValue();
                Map<String, Object> clean = new LinkedHashMap<>();
                clean.put("type", type);
                if (type.equals("categorical")) {
                    List<Object> allowed = (List<Object>) spec.get("choices");
                    Object raw = sp.get("choices");
                    List<Object> chosen = raw instanceof List<?> l ? new ArrayList<>(l) : new ArrayList<>();
                    if (chosen.size() < 2) f.put(fk, "Choisissez au moins 2 valeurs.");
                    else if (!allowed.containsAll(chosen)) f.put(fk, "Valeurs non autorisées.");
                    else clean.put("choices", chosen);
                } else {
                    if (!(sp.get("low") instanceof Number lo) || !(sp.get("high") instanceof Number hi)) { f.put(fk, "Renseignez un minimum et un maximum."); continue; }
                    double min = ((Number) spec.get("min")).doubleValue(), max = ((Number) spec.get("max")).doubleValue();
                    if (!(lo.doubleValue() < hi.doubleValue())) f.put(fk, "Le minimum doit être inférieur au maximum.");
                    else if (lo.doubleValue() < min || hi.doubleValue() > max) f.put(fk, "Limites autorisées : " + fmt(min) + " à " + fmt(max) + ".");
                    else if (type.equals("int")) { clean.put("low", lo.longValue()); clean.put("high", hi.longValue()); }
                    else { clean.put("low", lo.doubleValue()); clean.put("high", hi.doubleValue()); }
                }
                space.put(key, clean);
            }
        }
        if (!f.isEmpty()) throw ApiException.invalid(f);
        return new Clean(name, maxTrials, objective, repeats, safety, stopMode, patience, minutes, r.maxTotalTokens(),
                sampler, r.seed() != null ? r.seed() : (long) new Random().nextInt(1_000_000), space);
    }

    private static String fmt(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }
}
