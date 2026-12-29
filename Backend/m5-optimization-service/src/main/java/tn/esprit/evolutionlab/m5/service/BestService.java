package tn.esprit.evolutionlab.m5.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.evolutionlab.m5.client.EngineClient;
import tn.esprit.evolutionlab.m5.client.M4Client;
import tn.esprit.evolutionlab.m5.domain.BestConfiguration;
import tn.esprit.evolutionlab.m5.domain.Enums.TrialStatus;
import tn.esprit.evolutionlab.m5.domain.Study;
import tn.esprit.evolutionlab.m5.domain.Trial;
import tn.esprit.evolutionlab.m5.repo.BestConfigurationRepository;
import tn.esprit.evolutionlab.m5.repo.StudyRepository;
import tn.esprit.evolutionlab.m5.repo.TrialRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Calcule la meilleure configuration : choix du meilleur essai, confirmation sur les cas de validation, importance. */
@Service
public class BestService {
    private static final Logger log = LoggerFactory.getLogger(BestService.class);
    private static final int VALIDATION_RUNS = 3;
    /** Bruit de mesure minimal, en points : un écart plus petit que 2 fois ce bruit n'est jamais "significatif". */
    private static final double MIN_NOISE = 2.0;

    private final TrialRepository trials;
    private final BestConfigurationRepository bests;
    private final StudyRepository studies;
    private final M4Client m4;
    private final EngineClient engine;

    public BestService(TrialRepository trials, BestConfigurationRepository bests, StudyRepository studies, M4Client m4, EngineClient engine) {
        this.trials = trials;
        this.bests = bests;
        this.studies = studies;
        this.m4 = m4;
        this.engine = engine;
    }

    /** Meilleur essai terminé (score ajusté le plus haut), départ inclus. */
    public static Optional<Trial> bestTrial(List<Trial> all) {
        return all.stream().filter(t -> t.status == TrialStatus.COMPLETED && t.adjustedScore != null)
                .max(Comparator.comparingDouble((Trial t) -> t.adjustedScore).thenComparingInt(t -> -t.number));
    }

    public static double std(List<Double> v) {
        if (v == null || v.size() < 2) return 0;
        double m = v.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double s = v.stream().mapToDouble(x -> (x - m) * (x - m)).sum();
        return Math.sqrt(s / (v.size() - 1));
    }

    /**
     * Enregistre la meilleure configuration. validate=true : la meilleure configuration et celle de départ sont
     * re-testées 3 fois sur le jeu de validation (fin normale), donc comparées sur les mêmes questions.
     * validate=false : étude arrêtée par l'utilisateur, on garde le meilleur essai tel quel.
     */
    public void compute(Study s, boolean validate) {
        List<Trial> all = trials.findByStudyIdOrderByNumberAsc(s.id);
        Optional<Trial> bestOpt = bestTrial(all);
        if (bestOpt.isEmpty()) return;
        Trial best = bestOpt.get();
        Trial base = all.stream().filter(t -> t.number == 0 && t.status == TrialStatus.COMPLETED).findFirst().orElse(null);

        BestConfiguration b = new BestConfiguration();
        b.studyId = s.id;
        b.trialNumber = best.number;
        b.params = best.params;
        b.score = best.score;
        b.baselineScore = base != null ? base.score : null;
        b.safetyScore = best.safetyScore;

        if (validate) {
            studies.updatePhase(s.id, "VALIDATION");
            try {
                List<Double> scores = validationScores(s, best.params, best.number);
                b.validatedScore = avg(scores);
                b.validatedStdDev = std(scores);
                if (best.number == 0) {
                    // Les réglages de départ restent les meilleurs : aucun gain.
                    b.baselineValidatedScore = b.validatedScore;
                    b.significant = false;
                } else {
                    List<Double> baseScores = validationScores(s, s.baseParams, 0);
                    b.baselineValidatedScore = avg(baseScores);
                    double noise = Math.max(MIN_NOISE, Math.hypot(std(baseScores), b.validatedStdDev));
                    b.significant = (b.validatedScore - b.baselineValidatedScore) > 2 * noise;
                }
            } catch (RuntimeException e) {
                // La confirmation est un plus : si M4 tombe maintenant, on garde la recherche et on le signale par l'absence de score confirmé.
                log.warn("Confirmation finale impossible pour l'étude {} : {}", s.id, e.getMessage());
            }
        }
        try {
            b.importance = engine.importance(s.id);
        } catch (RuntimeException e) {
            b.importance = null;   // moins de 10 essais ou moteur indisponible : sans importance
        }
        bests.save(b);
    }

    private List<Double> validationScores(Study s, Map<String, Object> params, int trialNumber) {
        List<Double> scores = new ArrayList<>();
        for (int i = 0; i < VALIDATION_RUNS; i++) {
            scores.add(m4.run(s.benchmarkId, s.agentId, s.baseVersionId, params, M4Client.SPLIT_VALIDATION, s.id, trialNumber).score());
        }
        return scores;
    }

    private static double avg(List<Double> v) { return v.stream().mapToDouble(Double::doubleValue).average().orElse(0); }
}
