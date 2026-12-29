package com.aiagentlab.benchmark.logic;

import java.util.concurrent.Callable;
import java.util.function.Predicate;

/**
 * Règle de panne : 1 essai + autant de relances que d'attentes (1 s, 2 s, 4 s par défaut), puis l'erreur remonte.
 * Une manche qui échoue ainsi devient ERROR, jamais PASSED.
 */
public final class RetryPolicy {

    /** Permet de remplacer Thread.sleep dans les tests. */
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final long[] delaysMs;
    private final Sleeper sleeper;

    public RetryPolicy(long[] delaysMs, Sleeper sleeper) {
        this.delaysMs = delaysMs.clone();
        this.sleeper = sleeper;
    }

    public int maxAttempts() {
        return delaysMs.length + 1;
    }

    public <T> T call(Callable<T> action, Predicate<Exception> retryable) throws Exception {
        int attempt = 0;
        while (true) {
            try {
                return action.call();
            } catch (Exception e) {
                if (!retryable.test(e) || attempt >= delaysMs.length) {
                    throw e;
                }
                sleeper.sleep(delaysMs[attempt]);
                attempt++;
            }
        }
    }
}
