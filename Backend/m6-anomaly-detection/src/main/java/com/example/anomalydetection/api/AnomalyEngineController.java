package com.example.anomalydetection.api;

import com.example.anomalydetection.client.AnomalyEngineClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/anomaly-engine")
public class AnomalyEngineController {
    private final AnomalyEngineClient engine;

    public AnomalyEngineController(AnomalyEngineClient engine) {
        this.engine = engine;
    }

    @GetMapping("/health")
    public AnomalyEngineClient.EngineHealth health() {
        return engine.health();
    }

    @GetMapping("/model/info")
    public AnomalyEngineClient.EngineModelInfo modelInfo() {
        return engine.modelInfoForApi();
    }

    @PostMapping("/model/reload")
    public AnomalyEngineClient.EngineReloadResult reloadModel() {
        return engine.reloadModel();
    }

    @PostMapping("/score")
    public AnomalyEngineClient.EngineScore score(@RequestBody AnomalyEngineClient.ScoreRequest request) {
        return engine.scoreForApi(request);
    }

    @PostMapping("/detect")
    public AnomalyEngineClient.EngineDetectResponse detect(
            @RequestBody AnomalyEngineClient.EngineDetectRequest request) {
        return engine.detect(request);
    }
}
