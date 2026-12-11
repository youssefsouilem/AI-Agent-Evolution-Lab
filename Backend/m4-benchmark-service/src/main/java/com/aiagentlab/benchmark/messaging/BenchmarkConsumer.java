package com.aiagentlab.benchmark.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

/**
 * Atelier RabbitMQ, étape D : consommateur DE TEST dans M4, pour prouver que le message arrive.
 * Quand M7 sera prêt, M7 écoutera la même queue : mettre RABBITMQ_TEST_CONSUMER=false pour ne pas
 * lui voler les messages.
 */
@Service
@ConditionalOnExpression("'${m4.rabbitmq.enabled:false}' == 'true' and '${m4.rabbitmq.test-consumer:true}' == 'true'")
public class BenchmarkConsumer {

    @RabbitListener(queues = RabbitMQConfig.BENCHMARK_QUEUE)
    public void recevoirNotification(String message) {
        System.out.println("===========================");
        System.out.println("    NOUVELLE NOTIFICATION   ");
        System.out.println("===========================");
        System.out.println(message);
        System.out.println("===========================");
    }
}
