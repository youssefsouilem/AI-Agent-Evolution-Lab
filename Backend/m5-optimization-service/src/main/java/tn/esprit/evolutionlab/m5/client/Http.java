package tn.esprit.evolutionlab.m5.client;

import feign.FeignException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tn.esprit.evolutionlab.m5.web.ApiException;

import java.util.function.Supplier;

/** Petits outils communs aux clients HTTP : délais d'attente, traduction des erreurs, nouvelles tentatives. */
final class Http {
    private Http() {}

    static RestClient client(String baseUrl, int connectMs, int readMs) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(connectMs);
        f.setReadTimeout(readMs);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(f).build();
    }

    /** 404 -> introuvable ; service qui ne répond pas ou erreur 5xx -> 503. */
    static <T> T call(String serviceName, Supplier<T> action) {
        try {
            return action.get();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) throw ApiException.notFound("Élément introuvable.");
            if (e.getStatusCode().is4xxClientError()) throw ApiException.conflict("Demande refusée par " + serviceName + ".");
            throw ApiException.unavailable(serviceName + " est temporairement indisponible.");
        } catch (ResourceAccessException e) {
            throw ApiException.unavailable(serviceName + " ne répond pas.");
        }
    }

    /**
     * Même traduction pour les appels Feign : 404 -> introuvable ; 409 -> conflit ; autre 4xx -> refusé ;
     * 5xx, service absent d'Eureka ou connexion impossible -> 503.
     */
    static <T> T feign(String serviceName, Supplier<T> action) {
        try {
            return action.get();
        } catch (FeignException.NotFound e) {
            throw ApiException.notFound("Élément introuvable.");
        } catch (FeignException e) {
            int st = e.status();
            if (st == 409) throw ApiException.conflict("Demande refusée par " + serviceName + " : l'élément n'est pas prêt.");
            if (st >= 400 && st < 500) throw ApiException.conflict("Demande refusée par " + serviceName + ".");
            throw ApiException.unavailable(serviceName + " est temporairement indisponible.");
        }
    }

    /** Réessaie quand le service est indisponible (503). Les autres erreurs sont renvoyées tout de suite. */
    static <T> T retry(int attempts, Supplier<T> action) {
        ApiException last = null;
        for (int i = 1; i <= attempts; i++) {
            try {
                return action.get();
            } catch (ApiException e) {
                if (e.status().value() != 503) throw e;
                last = e;
                try { Thread.sleep(300L * i); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw last != null ? last : ApiException.unavailable("Service indisponible.");
    }
}
