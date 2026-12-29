package tn.esprit.mission.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "${m1.service-id:agent-service}", contextId = "m1Provisioning",
    url = "${m1.base-url:}")
public interface







M1ProvisioningApi {
    @PostMapping(value = "/api/agents/provision", consumes = "application/json")
    JsonNode provision(@RequestBody JsonNode request,
        @RequestHeader(value = "Authorization", required = false) String authorization,
        @RequestHeader(value = "X-Dev-User", required = false) String devUser,
        @RequestHeader(value = "X-Dev-Role", required = false) String devRole);
}
