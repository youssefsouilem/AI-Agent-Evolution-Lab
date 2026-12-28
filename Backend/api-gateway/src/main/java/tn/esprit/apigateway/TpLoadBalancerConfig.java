package tn.esprit.apigateway;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tn.esprit.loadbalancer.M3RandomLoadBalancerConfig;

/** Atelier Gateway : stratégie Random limitée à M3, activable pour la démonstration. */
@Configuration
@Profile("tp-random")
@LoadBalancerClient(name = "m3-mission-service", configuration = M3RandomLoadBalancerConfig.class)
public class TpLoadBalancerConfig {}
