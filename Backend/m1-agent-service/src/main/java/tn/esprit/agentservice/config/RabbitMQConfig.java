package tn.esprit.agentservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@EnableScheduling
public class RabbitMQConfig {

    @Bean
    public TopicExchange agentEventsExchange(
            @Value("${app.events.agent-exchange:agent.events}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue agentEventsAuditQueue(
            @Value("${app.events.queue-name:m1.agent-events.audit}") String queue
    ) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    public Binding agentEventsAuditBinding(Queue agentEventsAuditQueue, TopicExchange agentEventsExchange) {
        return BindingBuilder.bind(agentEventsAuditQueue).to(agentEventsExchange).with("agent.#");
    }

    @Bean
    public JacksonJsonMessageConverter jacksonJsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService agentExecutionExecutor() {
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "agent-execution");
            thread.setDaemon(true);
            return thread;
        });
    }
}
