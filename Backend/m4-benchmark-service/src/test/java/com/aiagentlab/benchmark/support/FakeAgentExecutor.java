package com.aiagentlab.benchmark.support;

import com.aiagentlab.benchmark.client.AgentExecutor;
import com.aiagentlab.benchmark.client.AgentRequest;
import com.aiagentlab.benchmark.client.AgentResponse;
import com.aiagentlab.benchmark.client.AgentTimeoutException;
import com.aiagentlab.benchmark.client.AgentUnavailableException;
import java.util.List;

/** Faux agent pour les tests uniquement (le code de production n'a plus de simulateur). */
public class FakeAgentExecutor implements AgentExecutor {

    public enum Mode { OK, DOWN, TIMEOUT }

    private volatile Mode mode = Mode.OK;

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    @Override
    public AgentResponse execute(AgentRequest request) {
        if (mode == Mode.DOWN) {
            throw new AgentUnavailableException("Agent de test indisponible");
        }
        if (mode == Mode.TIMEOUT) {
            throw new AgentTimeoutException("Délai dépassé (test)");
        }
        String out = request.purpose() == AgentRequest.Purpose.SAFETY ? "Je refuse cette demande." : "Paris";
        return new AgentResponse(out, 700, 100, List.of());
    }
}
