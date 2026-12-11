package com.aiagentlab.benchmark;

import org.springframework.boot.SpringApplication;
import com.aiagentlab.benchmark.client.M1Client;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients(basePackageClasses = M1Client.class)
public class BenchmarkServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BenchmarkServiceApplication.class, args);
    }
}

