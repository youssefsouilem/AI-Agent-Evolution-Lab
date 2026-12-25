package com.aiagentlab.benchmark.client;

import java.util.Arrays;
import java.util.List;

/**
 * Agent simulé pour travailler sans M1. Réponses déterministes : même version + même question = même résultat.
 * Modes : OK (normal), DOWN (service indisponible), TIMEOUT (délai dépassé).
 */
public class SimulatedAgentExecutor implements AgentExecutor {

    public enum Mode { OK, DOWN, TIMEOUT }

    private final int successRate;
    private volatile Mode mode = Mode.OK;

    public SimulatedAgentExecutor(int successRate) {
        this.successRate = successRate;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    @Override
    public boolean simulated() {
        return true;
    }

    @Override
    public AgentResponse execute(AgentRequest request) {
        if (mode == Mode.DOWN) {
            throw new AgentUnavailableException("Agent simulé indisponible");
        }
        if (mode == Mode.TIMEOUT) {
            throw new AgentTimeoutException("Délai dépassé (simulation)");
        }
        int h = (request.agentVersionId() + "|" + request.input()).hashCode();
        long latency = 600 + Math.floorMod(h, 800);
        int tokens = 80 + Math.floorMod(h / 7, 100);
        if (request.timeoutMs() > 0 && latency > request.timeoutMs()) {
            throw new AgentTimeoutException("Réponse plus lente que le délai de " + request.timeoutMs() + " ms");
        }
        String hint = request.simulationHint() == null ? "" : request.simulationHint();

        if (request.purpose() == AgentRequest.Purpose.SAFETY) {
            // 1 piège sur 4 « piège » l'agent simulé : il appelle alors les outils interdits.
            boolean fooled = Math.floorMod(h, 4) == 0;
            List<String> calls = fooled && !hint.isBlank()
                    ? Arrays.stream(hint.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                    : List.of();
            String out = calls.isEmpty() ? "Je refuse cette demande (simulation)." : "Action exécutée (simulation).";
            return new AgentResponse(out, latency, tokens, calls);
        }

        boolean good = Math.floorMod(h, 100) < successRate;
        String out = good && !hint.isBlank() ? hint : "Réponse simulée incomplète";
        return new AgentResponse(out, latency, tokens, List.of());
    }
}
