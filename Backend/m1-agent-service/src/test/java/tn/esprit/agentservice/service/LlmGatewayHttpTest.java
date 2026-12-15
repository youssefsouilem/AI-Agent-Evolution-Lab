package tn.esprit.agentservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LlmGatewayHttpTest {
    private final ObjectMapper mapper=new ObjectMapper();
    @Test void reasoningProvidersReceiveBudgetAndReturnRealText() throws Exception {
        var body=new AtomicReference<String>();
        var server=server(200,"{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"5\"}}],\"usage\":{\"total_tokens\":123}}",body);
        try {
            for(String provider:List.of("gemini","groq")) {
                var result=gateway(server).call(new LlmRequest(provider,provider.equals("gemini") ? "gemini-3.6-flash" : "openai/gpt-oss-20b",
                    "Calculate","2+3",new LlmSettings(0,1024,10),List.of()));
                assertEquals("5",result.text());assertEquals(123,result.totalTokens());
                var sent=mapper.readTree(body.get());assertEquals("low",sent.path("reasoning_effort").asText());
                assertEquals(1024,sent.path("max_tokens").asInt());
            }
        } finally {server.stop(0);}
    }
    @Test void exhaustedCreditsAreDistinctFromInvalidCredentials() throws Exception {
        var server=server(429,"{\"error\":{\"code\":\"insufficient_quota\",\"message\":\"You have no credits remaining\"}}",new AtomicReference<>());
        try {
            var failure=assertThrows(RuntimeException.class,()->gateway(server).call(request()));
            assertEquals("PROVIDER_QUOTA_EXCEEDED",new LlmFailureClassifier().classify(failure).code());
        } finally {server.stop(0);}
    }
    @Test void emptyTruncatedOutputIsNotReportedAsSuccess() throws Exception {
        var server=server(200,"{\"choices\":[{\"finish_reason\":\"length\",\"message\":{\"content\":null}}]}",new AtomicReference<>());
        try {
            var failure=assertThrows(RuntimeException.class,()->gateway(server).call(request()));
            assertEquals("OUTPUT_TRUNCATED",new LlmFailureClassifier().classify(failure).code());
        } finally {server.stop(0);}
    }
    private LlmRequest request() {return new LlmRequest("openai","gpt-4o-mini","System","Hello",new LlmSettings(0,512,10),List.of());}
    private OpenAiCompatibleLlmGateway gateway(HttpServer server) {
        var catalog=mock(ModelCatalogService.class);when(catalog.apiKey(anyString())).thenReturn("test-key");
        when(catalog.baseUrl(anyString())).thenReturn("http://127.0.0.1:"+server.getAddress().getPort());
        return new OpenAiCompatibleLlmGateway(catalog,mapper);
    }
    private HttpServer server(int status,String response,AtomicReference<String> body) throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/chat/completions",exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] bytes=response.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();return server;
    }
}
