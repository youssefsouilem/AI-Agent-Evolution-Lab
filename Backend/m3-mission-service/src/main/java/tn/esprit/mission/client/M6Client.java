package tn.esprit.mission.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.mission.dto.M6CheckRequest;
import tn.esprit.mission.dto.M6CheckResponse;

@FeignClient(name = "AnomalyDetection", contextId = "m6Monitoring", url = "${m6.base-url:http://localhost:8086}", configuration = M6ClientConfiguration.class)
public interface M6Client {
    @PostMapping("/api/anomaly-checks")
    M6CheckResponse check(@RequestBody M6CheckRequest request);
}
