package tn.esprit.agentservice.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "eureka.client.enabled", havingValue = "false", matchIfMissing = true)
@EnableFeignClients(clients = DirectToolClient.class)
public class DirectToolClientConfiguration {
}
