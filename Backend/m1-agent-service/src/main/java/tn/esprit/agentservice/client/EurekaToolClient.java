package tn.esprit.agentservice.client;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        name = "tool-service",
        contextId = "eurekaToolClient",
        configuration = OpenFeignConfig.class
)
public interface EurekaToolClient extends ToolClient {
}
