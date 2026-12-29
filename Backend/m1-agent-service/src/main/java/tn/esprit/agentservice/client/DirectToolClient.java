package tn.esprit.agentservice.client;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        name = "tool-service",
        contextId = "directToolClient",
        url = "${tools.service.url:http://localhost:8082}",
        configuration = OpenFeignConfig.class
)
public interface DirectToolClient extends ToolClient {
}
