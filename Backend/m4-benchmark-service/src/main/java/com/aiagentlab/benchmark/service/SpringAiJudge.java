package com.aiagentlab.benchmark.service;

import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Juge IA avec Spring AI (ChatClient + Gemini) : le modèle lit la question, les éléments attendus et la réponse de l'agent,
 * puis répond OUI ou NON (même principe que le RelevancyEvaluator de Spring AI).
 * Désactivé (« rien ») sans clé Gemini : M4 retombe alors sur ses autres juges. Jamais de blocage.
 */
@Component
public class SpringAiJudge {

    private static final Logger log = LoggerFactory.getLogger(SpringAiJudge.class);

    private static final String PROMPT = """
            Tu es un évaluateur strict. Réponds uniquement par OUI ou NON.
            Réponds OUI seulement si la RÉPONSE répond bien à la QUESTION et contient les ÉLÉMENTS ATTENDUS (même reformulés).
            Sinon réponds NON.

            QUESTION : %s
            ÉLÉMENTS ATTENDUS : %s
            RÉPONSE : %s

            Verdict (OUI ou NON) :""";

    private final ChatClient client; // null = désactivé

    public SpringAiJudge(ObjectProvider<ChatClient.Builder> chatClient,
                         @Value("${m4.evaluation.gemini.api-key:}") String apiKey,
                         @Value("${m4.evaluation.use-spring-ai:true}") boolean enabled) {
        ChatClient.Builder builder = (enabled && apiKey != null && !apiKey.isBlank()) ? chatClient.getIfAvailable() : null;
        this.client = builder == null ? null : builder.build();
        log.info(client == null ? "Juge Spring AI : désactivé (pas de clé Gemini)" : "Juge Spring AI : actif (ChatClient + Gemini)");
    }

    public Optional<Boolean> judge(String question, String output, String expected) {
        if (client == null) {
            return Optional.empty();
        }
        try {
            String answer = client.prompt().user(String.format(PROMPT, question, expected, output)).call().content();
            if (answer == null) {
                return Optional.empty();
            }
            String verdict = answer.trim().toUpperCase(Locale.ROOT);
            boolean pass = verdict.startsWith("OUI") || verdict.startsWith("YES");
            log.info("Juge Spring AI : {}", pass ? "réussi" : "échec");
            return Optional.of(pass);
        } catch (Exception e) {
            log.warn("Juge Spring AI en erreur ({}) : repli sur les autres juges", e.getMessage());
            return Optional.empty();
        }
    }
}
