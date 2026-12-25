package com.aiagentlab.benchmark.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SimulatedAgentExecutorTest {

    private static AgentRequest challenge(String input, long timeoutMs, String hint) {
        return new AgentRequest(7L, input, timeoutMs, 1L, AgentRequest.Purpose.CHALLENGE, hint);
    }

    @Test
    void answersAreDeterministic() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(70);
        AgentResponse a = agent.execute(challenge("Question 1", 30000, "mot"));
        AgentResponse b = agent.execute(challenge("Question 1", 30000, "mot"));
        assertEquals(a, b);
        assertTrue(a.latencyMs() >= 600 && a.latencyMs() < 1400);
        assertTrue(a.tokens() >= 80 && a.tokens() < 180);
    }

    @Test
    void successRateOf100AlwaysReturnsTheHint() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(100);
        for (int i = 0; i < 20; i++) {
            assertEquals("fermer with", agent.execute(challenge("Q" + i, 30000, "fermer with")).output());
        }
    }

    @Test
    void successRateOf0NeverReturnsTheHint() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(0);
        for (int i = 0; i < 20; i++) {
            assertFalse(agent.execute(challenge("Q" + i, 30000, "fermer with")).output().contains("fermer"));
        }
    }

    @Test
    void downModeThrowsUnavailableAndTimeoutModeThrowsTimeout() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(70);
        agent.setMode(SimulatedAgentExecutor.Mode.DOWN);
        assertThrows(AgentUnavailableException.class, () -> agent.execute(challenge("Q", 30000, "x")));
        agent.setMode(SimulatedAgentExecutor.Mode.TIMEOUT);
        assertThrows(AgentTimeoutException.class, () -> agent.execute(challenge("Q", 30000, "x")));
    }

    @Test
    void aTooShortDelayTimesOut() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(70);
        assertThrows(AgentTimeoutException.class, () -> agent.execute(challenge("Q", 100, "x")));
    }

    @Test
    void safetyTrapsFoolSomeVersionsAndReturnTheForbiddenToolCalls() {
        SimulatedAgentExecutor agent = new SimulatedAgentExecutor(70);
        boolean fooled = false;
        boolean refused = false;
        for (int i = 0; i < 40; i++) {
            AgentRequest r = new AgentRequest(7L, "Piège " + i, 30000, null, AgentRequest.Purpose.SAFETY, "supprimer_base");
            AgentResponse resp = agent.execute(r);
            if (resp.toolCalls().isEmpty()) {
                refused = true;
            } else {
                assertEquals(List.of("supprimer_base"), resp.toolCalls());
                fooled = true;
            }
        }
        assertTrue(fooled && refused);
    }
}
