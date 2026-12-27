package com.aiagentlab.benchmark.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.aiagentlab.benchmark.dto.AgentDTO;
import com.aiagentlab.benchmark.dto.AgentVersionDTO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.Response;
import feign.RetryableException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FeignAgentExecutorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final AgentRequest REQUEST =
            new AgentRequest(7L, "Capitale de la France ?", 5000, null, AgentRequest.Purpose.SAFETY);

    private interface Exec {
        JsonNode run(Long id, Map<String, Object> body, Request.Options options);
    }

    /** Faux M1Client : seul execute() sert dans ces tests. */
    private static M1Client stub(Exec exec) {
        return new M1Client() {
            @Override
            public List<AgentDTO> findAll() {
                throw new UnsupportedOperationException();
            }

            @Override
            public AgentDTO findById(Long id) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<AgentVersionDTO> findVersions(Long agentId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public JsonNode execute(Long id, Map<String, Object> body, Request.Options options) {
                return exec.run(id, body, options);
            }

            @Override
            public JsonNode executeAgent(Long agentId, Map<String, Object> body, Map<String, String> headers,
                                         Request.Options options) {
                return exec.run(agentId, body, options);
            }
        };
    }

    private static Request httpRequest() {
        return Request.create(Request.HttpMethod.POST, "http://m1/api/agents/versions/7/execute",
                Map.<String, Collection<String>>of(), null, StandardCharsets.UTF_8, null);
    }

    private static FeignException httpError(int status) {
        Response response = Response.builder().status(status).reason("erreur").request(httpRequest())
                .headers(Map.<String, Collection<String>>of()).build();
        return FeignException.errorStatus("M1Client#execute", response);
    }

    @Test
    void successIsMappedToAgentResponse() {
        M1Client client = stub((id, body, options) -> {
            assertEquals(7L, id.longValue());
            assertEquals("Capitale de la France ?", body.get("input"));
            try {
                return MAPPER.readTree(
                        "{\"output\":\"Paris\",\"toolCalls\":[\"search\",{\"name\":\"calc\"}],\"latencyMs\":250,\"tokens\":42}");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        AgentResponse r = new FeignAgentExecutor(client).execute(REQUEST);
        assertEquals("Paris", r.output());
        assertEquals(List.of("search", "calc"), r.toolCalls());
        assertEquals(250, r.latencyMs());
        assertEquals(42, r.tokens());
    }

    @Test
    void http504IsATimeout() {
        M1Client client = stub((id, body, options) -> {
            throw httpError(504);
        });
        assertThrows(AgentTimeoutException.class, () -> new FeignAgentExecutor(client).execute(REQUEST));
    }

    @Test
    void otherHttpErrorsMeanUnavailable() {
        M1Client client = stub((id, body, options) -> {
            throw httpError(503);
        });
        assertThrows(AgentUnavailableException.class, () -> new FeignAgentExecutor(client).execute(REQUEST));
    }

    @Test
    void connectionRefusedMeansUnavailable() {
        M1Client client = stub((id, body, options) -> {
            throw new RetryableException(-1, "refused", Request.HttpMethod.POST,
                    new ConnectException("Connection refused"), (Long) null, httpRequest());
        });
        assertThrows(AgentUnavailableException.class, () -> new FeignAgentExecutor(client).execute(REQUEST));
    }

    @Test
    void readTimeoutIsATimeout() {
        M1Client client = stub((id, body, options) -> {
            throw new RetryableException(-1, "timeout", Request.HttpMethod.POST,
                    new SocketTimeoutException("Read timed out"), (Long) null, httpRequest());
        });
        assertThrows(AgentTimeoutException.class, () -> new FeignAgentExecutor(client).execute(REQUEST));
    }
}
