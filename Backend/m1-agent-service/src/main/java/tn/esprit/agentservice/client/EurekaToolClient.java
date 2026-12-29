package tn.esprit.agentservice.client;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        name = "m2-mcp-security-service",
        contextId = "eurekaToolClient",
        configuration = OpenFeignConfig.class
)
public interface EurekaToolClient extends ToolClient {
}
