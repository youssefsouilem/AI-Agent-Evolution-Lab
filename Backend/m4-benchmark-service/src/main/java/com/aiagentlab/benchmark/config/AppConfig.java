package com.aiagentlab.benchmark.config;

import com.aiagentlab.benchmark.logic.RetryPolicy;
import com.aiagentlab.benchmark.client.AgentExecutor;
import com.aiagentlab.benchmark.client.FeignAgentExecutor;
import com.aiagentlab.benchmark.client.M1Client;
import com.aiagentlab.benchmark.client.M1AgentExecutor;
import com.aiagentlab.benchmark.client.SimulatedAgentExecutor;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AppConfig {

    /**
     * Agent utilisé par M4 :
     *  - M1_URL rempli                      : le vrai M1, appelé avec OpenFeign (synchrone) ;
     *  - M1_URL vide + m4.m1.use-eureka=true : le vrai M1 trouvé dans Eureka, appelé avec OpenFeign ;
     *  - sinon                              : l'agent simulé (M4 marche seul).
     * m4.m1.client=http garde l'ancien client HTTP Java (secours, sans Feign).
     */
    @Bean
    public AgentExecutor agentExecutor(@Value("${m4.simulation.success-rate:70}") int successRate,
                                       @Value("${m4.m1.url:}") String m1Url,
                                       @Value("${m4.m1.use-eureka:false}") boolean useEureka,
                                       @Value("${m4.m1.client:feign}") String clientType,
                                       @Value("${m4.m1.execute-path:/api/agents/versions/{id}/execute}") String m1Path,
                                       ObjectProvider<M1Client> m1Client,
                                       ObjectMapper mapper) {
        boolean hasUrl = m1Url != null && !m1Url.isBlank();
        if (!hasUrl && !useEureka) {
            return new SimulatedAgentExecutor(successRate);
        }
        if (hasUrl && "http".equalsIgnoreCase(clientType)) {
            return new M1AgentExecutor(mapper, m1Url.trim(), m1Path);
        }
        return new FeignAgentExecutor(m1Client.getObject());
    }

    /** 1 essai + 3 relances (1 s, 2 s, 4 s) quand l'agent est indisponible. */
    @Bean
    public RetryPolicy retryPolicy(@Value("${m4.retry.base-delay-ms:1000}") long baseDelayMs) {
        long[] delays = {baseDelayMs, baseDelayMs * 2, baseDelayMs * 4};
        return new RetryPolicy(delays, Thread::sleep);
    }

    /** Exécuteur des manches. async=false (tests) : tout s'exécute tout de suite, dans le même fil. */
    @Bean("m4Executor")
    public Executor m4Executor(@Value("${m4.async:true}") boolean async) {
        if (!async) {
            return new SyncTaskExecutor();
        }
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2);
        ex.setMaxPoolSize(4);
        ex.setQueueCapacity(50);
        ex.setThreadNamePrefix("m4-run-");
        ex.initialize();
        return ex;
    }
}
