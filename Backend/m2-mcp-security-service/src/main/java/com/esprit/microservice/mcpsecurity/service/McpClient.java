package com.esprit.microservice.mcpsecurity.service;

import com.esprit.microservice.mcpsecurity.entity.NiveauRisque;
import com.esprit.microservice.mcpsecurity.entity.ServeurMCP;
import com.esprit.microservice.mcpsecurity.entity.TypeTransport;
import com.esprit.microservice.mcpsecurity.exception.ApiException;
import com.esprit.microservice.mcpsecurity.util.JsonUtil;
import com.esprit.microservice.mcpsecurity.util.SecretCipher;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Client du protocole MCP (JSON-RPC 2.0 sur HTTP) : découverte (tools/list) et exécution (tools/call).
 * Le jeton du connecteur est envoyé en « Authorization: Bearer ».
 * Transport « Streamable HTTP » : la réponse peut être du JSON ou un flux SSE, et le serveur peut ouvrir une
 * session (en-tête Mcp-Session-Id). Le transport STDIO n'est pas géré.
 */
@Component
public class McpClient {

    public record ToolDescriptor(String name, String description, String inputSchemaJson, NiveauRisque risque) {
    }

    private static final Logger log = LoggerFactory.getLogger(McpClient.class);
    private static final String PROTOCOL_VERSION = "2025-03-26";

    private static final List<String> SENSIBLES = List.of("delete", "supprim", "remove", "drop", "merge", "fusion",
            "send", "envoy", "pay", "destroy");
    private static final List<String> ECRITURES = List.of("create", "cree", "créer", "update", "modif", "write",
            "ecrire", "écrire", "post", "comment", "commit", "push", "add", "ajout");

    private final JsonParser json = JsonParserFactory.getJsonParser();
    private final RestClient restClient;
    private final SecretCipher cipher;

    public McpClient(SecretCipher cipher) {
        this.cipher = cipher;
        // Délais maximum : un serveur MCP lent ne doit pas bloquer M2
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    /** Découverte avec le jeton enregistré (chiffré) du serveur. */
    public List<ToolDescriptor> listTools(ServeurMCP serveur) {
        return listTools(serveur, cipher.decrypt(serveur.getSecretChiffre()));
    }

    /** Découverte avec un jeton donné en clair (utilisée aussi par « Tester la connexion »). */
    public List<ToolDescriptor> listTools(ServeurMCP serveur, String secret) {
        String session = initialize(serveur, secret);
        Map<String, Object> result = rpc(serveur, secret, session, "tools/list", Map.of()).result();
        List<ToolDescriptor> tools = new ArrayList<>();
        if (result.get("tools") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> t && t.get("name") != null) {
                    String name = String.valueOf(t.get("name"));
                    tools.add(new ToolDescriptor(
                            name,
                            t.get("description") == null ? "" : String.valueOf(t.get("description")),
                            JsonUtil.toJson(t.get("inputSchema") == null ? Map.of() : t.get("inputSchema")),
                            evaluerRisque(name, t)));
                }
            }
        }
        return tools;
    }

    public Map<String, Object> callTool(ServeurMCP serveur, String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments == null ? Map.of() : arguments);
        String secret = cipher.decrypt(serveur.getSecretChiffre());
        return rpc(serveur, secret, initialize(serveur, secret), "tools/call", params).result();
    }

    /** Texte d'un résultat MCP : les éléments « text » de « content », un par ligne. */
    public static String texte(Map<String, Object> result) {
        StringBuilder sb = new StringBuilder();
        if (result.get("content") instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> m && m.get("text") != null) {
                    sb.append(sb.isEmpty() ? "" : "\n").append(m.get("text"));
                }
            }
        }
        return sb.isEmpty() ? JsonUtil.toJson(result) : sb.toString();
    }

    /** Ouvre la session MCP. Renvoie l'identifiant de session, ou null si le serveur n'en utilise pas. */
    private String initialize(ServeurMCP serveur, String secret) {
        String session = rpc(serveur, secret, null, "initialize", Map.of(
                "protocolVersion", PROTOCOL_VERSION,
                "capabilities", Map.of(),
                "clientInfo", Map.of("name", "m2-mcp-security-service", "version", "1.0"))).session();
        send(serveur, secret, session, Map.of("jsonrpc", "2.0", "method", "notifications/initialized"));
        return session;
    }

    /** Annotations MCP (readOnlyHint, destructiveHint) en priorité, sinon déduction d'après le nom. */
    private NiveauRisque evaluerRisque(String name, Map<?, ?> tool) {
        if (tool.get("annotations") instanceof Map<?, ?> annotations) {
            if (Boolean.TRUE.equals(annotations.get("destructiveHint"))) {
                return NiveauRisque.SENSIBLE;
            }
            if (Boolean.TRUE.equals(annotations.get("readOnlyHint"))) {
                return NiveauRisque.LECTURE;
            }
        }
        String n = name.toLowerCase();
        for (String k : SENSIBLES) {
            if (n.contains(k)) {
                return NiveauRisque.SENSIBLE;
            }
        }
        for (String k : ECRITURES) {
            if (n.contains(k)) {
                return NiveauRisque.ECRITURE;
            }
        }
        return NiveauRisque.LECTURE;
    }

    private record Reponse(Map<String, Object> result, String session) {
    }

    private Reponse rpc(ServeurMCP serveur, String secret, String session, String method, Map<String, Object> params) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("jsonrpc", "2.0");
        request.put("id", 1);
        request.put("method", method);
        request.put("params", params);

        ResponseEntity<String> http = send(serveur, secret, session, request);
        Map<String, Object> response = lire(http, serveur);
        if (response.get("error") != null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Erreur MCP : " + response.get("error"));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> result = response.get("result") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        return new Reponse(result, http.getHeaders().getFirst("Mcp-Session-Id"));
    }

    private ResponseEntity<String> send(ServeurMCP serveur, String secret, String session, Map<String, Object> body) {
        if (serveur.getTypeTransport() != TypeTransport.HTTP) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Seul le transport HTTP est géré par M2");
        }
        try {
            return restClient.post()
                    .uri(serveur.getAdresse())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                    .headers(h -> {
                        if (secret != null && !secret.isBlank()) {
                            h.setBearerAuth(secret);
                        }
                        if (session != null) {
                            h.set("Mcp-Session-Id", session);
                        }
                    })
                    .body(JsonUtil.toJson(body).getBytes(StandardCharsets.UTF_8))
                    .exchange((req, res) -> {
                        byte[] octets = res.getBody().readAllBytes();
                        if (res.getStatusCode().isError()) {
                            throw new ApiException(HttpStatus.BAD_GATEWAY, "Serveur MCP « " + serveur.getNom()
                                    + " » : réponse HTTP " + res.getStatusCode().value());
                        }
                        return ResponseEntity.status(res.getStatusCode()).headers(res.getHeaders())
                                .body(new String(octets, StandardCharsets.UTF_8));
                    });
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Serveur MCP {} injoignable : {}", serveur.getAdresse(), e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Serveur MCP « " + serveur.getNom() + " » injoignable");
        }
    }

    /** Lit la réponse JSON-RPC : corps JSON, ou dernière ligne « data: » d'un flux SSE qui contient la réponse. */
    private Map<String, Object> lire(ResponseEntity<String> http, ServeurMCP serveur) {
        String body = http.getBody() == null ? "" : http.getBody().trim();
        MediaType type = http.getHeaders().getContentType();
        try {
            if (type != null && type.isCompatibleWith(MediaType.TEXT_EVENT_STREAM)) {
                for (String evenement : body.split("\\R\\R")) {
                    String data = evenement.lines().filter(l -> l.startsWith("data:"))
                            .map(l -> l.substring(5).trim()).reduce("", String::concat);
                    if (data.isEmpty()) {
                        continue;
                    }
                    Map<String, Object> message = json.parseMap(data);
                    if (message.containsKey("result") || message.containsKey("error")) {
                        return message;
                    }
                }
            } else if (!body.isEmpty()) {
                return json.parseMap(body);
            }
        } catch (Exception e) {
            log.warn("Réponse MCP illisible de {} : {}", serveur.getAdresse(), e.getMessage());
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY,
                "Réponse vide ou illisible du serveur MCP « " + serveur.getNom() + " »");
    }
}
