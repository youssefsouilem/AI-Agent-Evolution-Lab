package tn.esprit.mission;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.Retryer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.http.HttpMessageConverters;
import org.springframework.cloud.openfeign.support.*;
import tn.esprit.mission.client.M6Client;
import tn.esprit.mission.dto.M6CheckRequest;

class M6FeignContractTest {
    @Test void sendsNativeContractOverHttpAndDecodesM6Response() throws Exception {
        var calls = new AtomicInteger();
        var received = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/anomaly-checks", exchange -> {
            calls.incrementAndGet();assertEquals("POST",exchange.getRequestMethod());
            received.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] response="""
                {"id":9,"executionId":17,"agentId":5,"agentVersionId":51,"severity":"NONE",
                "anomalyDetected":false,"blocking":false,"reason":"NONE","source":"RULE","checkedAt":"2026-12-15T00:00:00"}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(201,response.length);
            try(var output=exchange.getResponseBody()){output.write(response);}
        });
        server.start();
        try {
            var api=Feign.builder().contract(new SpringMvcContract())
                .encoder(new SpringEncoder(()->new HttpMessageConverters()))
                .decoder(new SpringDecoder(()->new HttpMessageConverters()))
                .retryer(Retryer.NEVER_RETRY).target(M6Client.class,"http://127.0.0.1:"+server.getAddress().getPort());
            var request=new M6CheckRequest(17L,5L,51L,1500,200,0,"SUCCESS",null);
            var response=api.check(request);var mapper=new ObjectMapper();
            assertEquals(mapper.readTree(mapper.writeValueAsString(request)),mapper.readTree(received.get()));
            assertEquals("NONE",response.severity());assertEquals("RULE",response.source());assertEquals(1,calls.get());
        } finally {server.stop(0);}
    }
}
