package tn.esprit.agentservice.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import tn.esprit.agentservice.entity.OutboxEvent;
import tn.esprit.agentservice.entity.OutboxStatus;
import tn.esprit.agentservice.repository.OutboxEventRepository;
import tn.esprit.agentservice.service.OutboxDispatchService;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentEventPublisherTest {

    @Test
    void publishesEveryEventWithSchemaValidJsonAndExpectedRabbitRoute() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        OutboxEventRepository outboxRepository = mock(OutboxEventRepository.class);
        AgentEventPublisher publisher = new AgentEventPublisher(
                outboxRepository, objectMapper, true, "agent.created", "agent.updated", "agent.deleted",
                "agent.executed", "agent.execution.failed");
        JsonSchemaFactory schemaFactory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);

        List<EventCase> eventCases = eventCases();
        List<OutboxEvent> outboxEvents = new ArrayList<>();
        for (EventCase eventCase : eventCases) {
            publisher.publish(eventCase.event());
            var captor = org.mockito.ArgumentCaptor.forClass(OutboxEvent.class);
            verify(outboxRepository).save(captor.capture());
            OutboxEvent outboxEvent = captor.getValue();
            clearInvocations(outboxRepository);
            outboxEvents.add(outboxEvent);

            assertEquals(eventCase.routingKey(), outboxEvent.getRoutingKey());
            JsonNode payload = objectMapper.readTree(outboxEvent.getPayload());
            Path schemaPath = Path.of("..", "shared-contracts", "events", eventCase.schemaFile()).normalize();
            JsonSchema schema = schemaFactory.getSchema(objectMapper.readTree(Files.readString(schemaPath)));
            var violations = schema.validate(payload);
            assertTrue(violations.isEmpty(), violations.toString());
        }

        OutboxEventRepository dispatchRepository = mock(OutboxEventRepository.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(eq("agent.events"), any(String.class), any(Message.class),
                any(CorrelationData.class));

        for (int i = 0; i < eventCases.size(); i++) {
            EventCase eventCase = eventCases.get(i);
            OutboxEvent outboxEvent = outboxEvents.get(i);
            when(dispatchRepository.lockReadyEvents(eq(OutboxStatus.PENDING), any(LocalDateTime.class),
                    any(PageRequest.class))).thenReturn(List.of(outboxEvent));

            assertTrue(new OutboxDispatchService(dispatchRepository, rabbitTemplate, "agent.events", 10, 100)
                    .dispatchOne());

            var messageCaptor = org.mockito.ArgumentCaptor.forClass(Message.class);
            verify(rabbitTemplate).send(eq("agent.events"), eq(eventCase.routingKey()), messageCaptor.capture(),
                    any(CorrelationData.class));
            Message message = messageCaptor.getValue();
            assertEquals(outboxEvent.getPayload(), new String(message.getBody(), StandardCharsets.UTF_8));
            assertEquals(MessageDeliveryMode.PERSISTENT, message.getMessageProperties().getDeliveryMode());
            assertEquals("application/json", message.getMessageProperties().getContentType());
            clearInvocations(rabbitTemplate);
        }
    }

    private List<EventCase> eventCases() {
        return List.of(
                new EventCase(AgentEvent.create(AgentEventType.AGENT_CREATED, "agent-service", 1L, null),
                        "agent.created", "agent-created.schema.json"),
                new EventCase(AgentEvent.create(AgentEventType.AGENT_UPDATED, "agent-service", 1L, null),
                        "agent.updated", "agent-updated.schema.json"),
                new EventCase(AgentEvent.create(AgentEventType.AGENT_DELETED, "agent-service", 1L, null),
                        "agent.deleted", "agent-deleted.schema.json"),
                new EventCase(AgentEvent.execution(AgentEventType.AGENT_EXECUTED, "agent-service", 1L, 2L,
                        3L, "COMPLETED", 12L, 10, 20, 30, 0, null),
                        "agent.executed", "agent-executed.schema.json"),
                new EventCase(AgentEvent.execution(AgentEventType.AGENT_EXECUTION_FAILED, "agent-service", 1L, 2L,
                        3L, "FAILED", 12L, null, null, null, 0, "TEST_FAILURE"),
                        "agent.execution.failed", "agent-execution-failed.schema.json")
        );
    }

    private record EventCase(AgentEvent event, String routingKey, String schemaFile) {
    }
}
