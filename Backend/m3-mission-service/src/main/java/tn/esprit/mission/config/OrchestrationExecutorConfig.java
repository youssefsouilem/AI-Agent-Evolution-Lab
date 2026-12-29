package tn.esprit.mission.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class OrchestrationExecutorConfig {
    @Bean("orchestrationExecutor")
    public ThreadPoolTaskExecutor orchestrationExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("orchestrator-");
        executor.setTaskDecorator(task -> {
            var captured = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
            captured.setAuthentication(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
            return () -> {
                var previous = org.springframework.security.core.context.SecurityContextHolder.getContext();
                try {
                    org.springframework.security.core.context.SecurityContextHolder.setContext(captured);
                    task.run();
                } finally {
                    org.springframework.security.core.context.SecurityContextHolder.setContext(previous);
                }
            };
        });
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }
}
