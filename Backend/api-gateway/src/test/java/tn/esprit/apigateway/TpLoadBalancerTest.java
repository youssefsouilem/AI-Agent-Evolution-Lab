package tn.esprit.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RoundRobinLoadBalancer;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.cloud.loadbalancer.config.LoadBalancerAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.*;

class TpLoadBalancerTest {
    @Configuration(proxyBeanMethods = false)
    @LoadBalancerClients
    static class DiscoveryConfiguration {}

    @Test
    void randomIsLimitedToM3AndOnlyEnabledByTheWorkshopProfile() {
        var runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(LoadBalancerAutoConfiguration.class))
            .withUserConfiguration(DiscoveryConfiguration.class, TpLoadBalancerConfig.class);
        runner.run(context -> {
            var factory = context.getBean(LoadBalancerClientFactory.class);
            assertInstanceOf(RoundRobinLoadBalancer.class, factory.getInstance("m3-mission-service"));
        });
        runner.withPropertyValues("spring.profiles.active=tp-random").run(context -> {
            var factory = context.getBean(LoadBalancerClientFactory.class);
            assertInstanceOf(RandomLoadBalancer.class, factory.getInstance("m3-mission-service"));
            assertInstanceOf(RoundRobinLoadBalancer.class, factory.getInstance("agent-service"));
        });
    }
}
