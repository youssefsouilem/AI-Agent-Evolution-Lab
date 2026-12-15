package tn.esprit.evolutionlab.m5.client;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tn.esprit.evolutionlab.m5.config.M5Properties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Appels vers le moteur Optuna (Python, FastAPI) : create / ask / tell / convergence / importance. */
@Component
public class EngineClient {
    public record Ask(int trialNumber, Map<String, Object> params) {}

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {};
    private static final String NAME = "Le moteur d'optimisation";

    private final RestClient rc;
    private final String key;

    public EngineClient(M5Properties props) {
        this.rc = Http.client(props.engineUrl(), 3000, 30000);
        this.key = props.engineKey();
    }

    private void auth(HttpHeaders h) {
        if (key != null && !key.isBlank()) h.set("X-Engine-Key", key);
    }

    /** Crée l'étude Optuna, ou la reprend si elle existe déjà (reprise après un échec). */
    public Map<String, Object> createStudy(long studyId, String sampler, Long seed, Map<String, Object> searchSpace, Map<String, Object> baseline) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("studyId", studyId);
        body.put("sampler", sampler);
        body.put("seed", seed);
        body.put("searchSpace", searchSpace);
        body.put("baselineParams", baseline);
        return Http.call(NAME, () -> rc.post().uri("/studies").headers(this::auth).body(body).retrieve().body(MAP));
    }

    @SuppressWarnings("unchecked")
    public Ask ask(long studyId, Map<String, Object> searchSpace) {
        Map<String, Object> res = Http.call(NAME, () -> rc.post().uri("/studies/{id}/ask", studyId)
                .headers(this::auth).body(Map.of("searchSpace", searchSpace)).retrieve().body(MAP));
        return new Ask(((Number) res.get("trialNumber")).intValue(), (Map<String, Object>) res.get("params"));
    }

    public void tell(long studyId, int trialNumber, double value, boolean failed, Map<String, Object> log) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("trialNumber", trialNumber);
        body.put("value", value);
        body.put("state", failed ? "FAIL" : "COMPLETE");
        if (log != null) body.put("log", log);
        Http.call(NAME, () -> rc.post().uri("/studies/{id}/tell", studyId).headers(this::auth).body(body).retrieve().toBodilessEntity());
    }

    public Map<String, Object> convergence(long studyId, double noise, int minTrials, int nParams) {
        return Http.call(NAME, () -> rc.get().uri("/studies/{id}/convergence?noise={n}&minTrials={m}&nParams={p}",
                studyId, noise, minTrials, nParams).headers(this::auth).retrieve().body(MAP));
    }

    public List<Map<String, Object>> importance(long studyId) {
        return Http.call(NAME, () -> rc.get().uri("/studies/{id}/importance", studyId).headers(this::auth).retrieve().body(LIST));
    }

    public void delete(long studyId) {
        try {
            Http.call(NAME, () -> rc.delete().uri("/studies/{id}", studyId).headers(this::auth).retrieve().toBodilessEntity());
        } catch (RuntimeException ignored) {
            // Le moteur est peut-être arrêté : on ne bloque pas la suppression de l'étude.
        }
    }

    public boolean ping() {
        try {
            rc.get().uri("/health").retrieve().toBodilessEntity();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
