package tn.esprit.eureka;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class EurekaApplicationTests {
    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void dashboardAndHealthEndpointAreAvailable() throws Exception {
        assertThat(get("/").statusCode()).isEqualTo(200);
        assertThat(get("/actuator/health").statusCode()).isEqualTo(200);
    }

    @Test
    void acceptsAClientRegistration() throws Exception {
        String instance = """
                {
                  "instance": {
                    "instanceId": "test-client:test-instance",
                    "hostName": "localhost",
                    "app": "TEST-CLIENT",
                    "ipAddr": "127.0.0.1",
                    "status": "UP",
                    "port": {"$": 8081, "@enabled": "true"},
                    "dataCenterInfo": {
                      "@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                      "name": "MyOwn"
                    }
                  }
                }
                """;
        HttpResponse<String> registration = httpClient.send(
                HttpRequest.newBuilder(uri("/eureka/apps/TEST-CLIENT"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(instance))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(registration.statusCode()).isIn(200, 201, 204);
        HttpResponse<String> registered = get("/eureka/apps/TEST-CLIENT");
        assertThat(registered.statusCode()).isEqualTo(200);
        assertThat(registered.body()).contains("test-client:test-instance");
    }

    @Test
    void doesNotRegisterTheServerAsItsOwnClient() throws Exception {
        HttpResponse<String> registry = get("/eureka/apps");
        assertThat(registry.statusCode()).isEqualTo(200);
        assertThat(registry.body()).doesNotContain("EUREKA");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(uri(path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
