package com.aiagentlab.benchmark.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.aiagentlab.benchmark.client.AgentUnavailableException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {

    private static boolean unavailable(Exception e) {
        return e instanceof AgentUnavailableException;
    }

    @Test
    void retriesWithTheConfiguredDelaysThenSucceeds() throws Exception {
        List<Long> waits = new ArrayList<>();
        RetryPolicy policy = new RetryPolicy(new long[]{1000, 2000, 4000}, waits::add);
        AtomicInteger calls = new AtomicInteger();
        String result = policy.call(() -> {
            if (calls.incrementAndGet() <= 3) {
                throw new AgentUnavailableException("down");
            }
            return "ok";
        }, RetryPolicyTest::unavailable);
        assertEquals("ok", result);
        assertEquals(4, calls.get());
        assertEquals(List.of(1000L, 2000L, 4000L), waits);
    }

    @Test
    void givesUpAfterTheLastRetry() {
        RetryPolicy policy = new RetryPolicy(new long[]{1, 2, 4}, ms -> { });
        AtomicInteger calls = new AtomicInteger();
        assertThrows(AgentUnavailableException.class, () -> policy.call(() -> {
            calls.incrementAndGet();
            throw new AgentUnavailableException("down");
        }, RetryPolicyTest::unavailable));
        assertEquals(4, calls.get()); // 1 essai + 3 relances
        assertEquals(4, policy.maxAttempts());
    }

    @Test
    void doesNotRetryOtherErrors() {
        RetryPolicy policy = new RetryPolicy(new long[]{1, 2, 4}, ms -> { });
        AtomicInteger calls = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> policy.call(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("bug");
        }, RetryPolicyTest::unavailable));
        assertEquals(1, calls.get());
    }
}
