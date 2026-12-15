package tn.esprit.evolutionlab.m5;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;
import tn.esprit.evolutionlab.m5.config.M5Properties;

@SpringBootApplication
@EnableDiscoveryClient   // M5 s'enregistre dans Eureka sous le nom m5-optimization-service
@EnableFeignClients      // active les clients Feign vers M1 et M4 (package client.feign)
@EnableScheduling
@EnableConfigurationProperties(M5Properties.class)
public class M5Application {
    public static void main(String[] args) {
        SpringApplication.run(M5Application.class, args);
    }
}
