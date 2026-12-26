package com.aiagentlab.benchmark.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class TestAgentConfig {

    @Bean
    public FakeAgentExecutor agentExecutor() {
        return new FakeAgentExecutor();
    }
}
