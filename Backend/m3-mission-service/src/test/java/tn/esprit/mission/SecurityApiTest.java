package tn.esprit.mission;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:h2:mem:security-audit;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "security.enabled=true",
    "orchestrator.enabled=false",
    "eureka.client.enabled=false",
    "spring.cloud.config.enabled=false",
  }
)
@AutoConfigureMockMvc
class SecurityApiTest {
  @Test
  void swaggerOriginReachesValidationAndRoleChecksWithoutOpeningOtherOrigins() throws Exception {
    String origin = "http://localhost:8089";
    mvc.perform(options("/api/missions").header("Origin", origin)
        .header("Access-Control-Request-Method", "POST")
        .header("Access-Control-Request-Headers", "authorization,content-type"))
      .andExpect(status().isOk())
      .andExpect(header().string("Access-Control-Allow-Origin", origin));
    token("swagger-user", "alice", "user");
    mvc.perform(post("/api/missions").header("Origin", origin)
        .header("Authorization", "Bearer swagger-user")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"\",\"objective\":\"Test CORS Swagger.\",\"selectionMode\":\"MANUAL\",\"maxAttempts\":1}"))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.title").value("Validation failed"));
    mvc.perform(put("/api/orchestration-settings").header("Origin", origin)
        .header("Authorization", "Bearer swagger-user")
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isForbidden());
    mvc.perform(options("/api/missions").header("Origin", "https://untrusted.example")
        .header("Access-Control-Request-Method", "POST"))
      .andExpect(status().isForbidden());
  }

  @Test
  void swaggerLoadsWithoutExposingProtectedMissionData() throws Exception {
    mvc.perform(get("/v3/api-docs"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.servers[0].url").value("/m3"))
      .andExpect(jsonPath("$.components.securitySchemes.keycloakLogin.type").value("oauth2"));
    mvc.perform(get("/api/missions")).andExpect(status().isUnauthorized());
  }

  @Test
  void openApiDocumentsAcceptedExecutionsAndProtectedOperations() throws Exception {
    var result = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
    var contract = mapper.readTree(result.getResponse().getContentAsString());
    for (String path : List.of("/api/missions/{missionId}/execute", "/api/executions/{executionId}/resume")) {
      var responses = contract.path("paths").path(path).path("post").path("responses");
      org.junit.jupiter.api.Assertions.assertTrue(responses.has("202"));
      org.junit.jupiter.api.Assertions.assertFalse(responses.has("200"));
      org.junit.jupiter.api.Assertions.assertTrue(responses.path("202").has("content"));
    }
    contract.path("paths").forEach(path -> path.forEach(operation -> {
      var responses = operation.path("responses");
      org.junit.jupiter.api.Assertions.assertTrue(responses.has("401"));
      org.junit.jupiter.api.Assertions.assertTrue(responses.has("403"));
    }));
    org.junit.jupiter.api.Assertions.assertEquals("bearer", contract.path("components")
      .path("securitySchemes").path("keycloakBearer").path("scheme").asText());
    org.junit.jupiter.api.Assertions.assertEquals("#/components/schemas/ProblemDetail", contract.path("paths")
      .path("/api/monitoring/check").path("post").path("responses").path("404")
      .path("content").path("application/problem+json").path("schema").path("$ref").asText());
  }
  @Test
  void actuatorDiagnosticsRequireAdmin() throws Exception {
    mvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());
    token("actuator-user", "user", "user");
    mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer actuator-user"))
      .andExpect(status().isForbidden());
    token("actuator-admin", "admin", "admin");
    mvc.perform(get("/actuator/info").header("Authorization", "Bearer actuator-admin"))
      .andExpect(status().isOk());
    mvc.perform(get("/actuator/loggers").header("Authorization", "Bearer actuator-admin"))
      .andExpect(status().isOk());
  }

  @Autowired
  MockMvc mvc;

  @Autowired
  ObjectMapper mapper;

  @MockitoBean
  JwtDecoder jwtDecoder;

  void token(String token, String subject, String role) {
    when(jwtDecoder.decode(token)).thenReturn(
      Jwt.withTokenValue(token)
        .header("alg", "RS256")
        .subject(subject)
        .claim("realm_access", Map.of("roles", List.of(role)))
        .build()
    );
  }

  @Test
  void anonymousRequestIsRejectedAndUserCannotChangeAdminSettings() throws Exception {
    mvc
      .perform(get("/actuator/health"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/api/missions")).andExpect(status().isUnauthorized());
    token("user-token", "alice", "user");
    mvc
      .perform(
        put("/api/orchestration-settings")
          .header("Authorization", "Bearer user-token")
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            """
            {"maxRetries":3,"maxDuration":300,"maxStepDuration":30,"maxSteps":30,"maxConcurrent":2,"allowConditions":true}
            """
          )
      )
      .andExpect(status().isForbidden());
    token("admin-token", "admin", "admin");
    mvc
      .perform(
        get("/api/orchestration-settings").header(
          "Authorization",
          "Bearer admin-token"
        )
      )
      .andExpect(status().isOk());
  }

  @Test
  void ownerComesFromJwtAndOtherUsersCannotReadOrExecuteMission() throws Exception {
    token("alice-token", "alice", "user");
    token("bob-token", "bob", "user");
    token("admin-token", "admin", "admin");
    var response = mvc
      .perform(
        post("/api/missions")
          .header("Authorization", "Bearer alice-token")
          .contentType(MediaType.APPLICATION_JSON)
          .content(
            """
            {"name":"Mission privée","objective":"Exécuter un test","selectionMode":"MANUAL","maxAttempts":2,"ownerId":"bob"}
            """
          )
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.ownerId").value("alice"))
      .andReturn();
    long id = mapper
      .readTree(response.getResponse().getContentAsString())
      .get("id")
      .asLong();
    mvc
      .perform(
        get("/api/missions/{id}", id).header(
          "Authorization",
          "Bearer bob-token"
        )
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        post("/api/missions/{id}/execute", id).header(
          "Authorization",
          "Bearer bob-token"
        )
      )
      .andExpect(status().isForbidden());
    mvc
      .perform(
        get("/api/missions/{id}", id).header(
          "Authorization",
          "Bearer admin-token"
        )
      )
      .andExpect(status().isOk());
    mvc
      .perform(get("/api/missions").header("Authorization", "Bearer bob-token"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.totalElements").value(0));
  }
}
