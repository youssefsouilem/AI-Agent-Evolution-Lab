package com.aiagentlab.benchmark.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Test de bout en bout avec l'agent simulé (exécution synchrone grâce au profil « test »). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M4ApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private long createBenchmark() throws Exception {
        String body = mvc.perform(post("/api/benchmarks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test\"}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private void addChallenge(long id, String title, String split) throws Exception {
        mvc.perform(post("/api/benchmarks/" + id + "/challenges").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"" + title + "\",\"prompt\":\"Question " + title
                        + "\",\"expectedKeywords\":\"paris\",\"split\":\"" + split + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void benchmarkCanBeUpdatedUntilValidated() throws Exception {
        long id = createBenchmark();
        mvc.perform(patch("/api/benchmarks/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Renommé\",\"description\":\"Nouvelle description\",\"weightSuccess\":60,\"weightLatency\":25,\"weightCost\":15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renommé"))
                .andExpect(jsonPath("$.description").value("Nouvelle description"))
                .andExpect(jsonPath("$.weightSuccess").value(60));
        mvc.perform(patch("/api/benchmarks/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"weightSuccess\":50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_WEIGHTS"));
        mvc.perform(patch("/api/benchmarks/999999").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void weightsMustSumTo100() throws Exception {
        mvc.perform(post("/api/benchmarks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\",\"weightSuccess\":50,\"weightLatency\":20,\"weightCost\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_WEIGHTS"));
    }

    @Test
    void runCompletesAndAppearsInRanking() throws Exception {
        long id = createBenchmark();
        addChallenge(id, "A", "OPTIMIZATION");
        addChallenge(id, "B", "VALIDATION");
        String body = mvc.perform(post("/api/benchmarks/runs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"benchmarkId\":" + id + ",\"agentVersionId\":7}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        long runId = json.readTree(body).get("runId").asLong();
        mvc.perform(get("/api/benchmarks/runs/" + runId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/benchmarks/" + id + "/results")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].agentVersionId").value(7));
        mvc.perform(get("/api/evaluations").param("runId", String.valueOf(runId)))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void agentDownGivesErrorThenRetryCreatesNewRun() throws Exception {
        long id = createBenchmark();
        addChallenge(id, "A", "VALIDATION");
        mvc.perform(put("/api/dev/simulation").contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"DOWN\"}"))
                .andExpect(status().isOk());
        String body = mvc.perform(post("/api/benchmarks/runs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"benchmarkId\":" + id + ",\"agentVersionId\":8}"))
                .andReturn().getResponse().getContentAsString();
        long runId = json.readTree(body).get("runId").asLong();
        mvc.perform(get("/api/benchmarks/runs/" + runId)).andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.errorCode").value("M1_UNAVAILABLE"));
        mvc.perform(put("/api/dev/simulation").contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"OK\"}"));
        String retry = mvc.perform(post("/api/benchmarks/runs/" + runId + "/retry"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(retry);
        mvc.perform(get("/api/benchmarks/runs/" + runId))
                .andExpect(jsonPath("$.retriedByRunId").value(node.get("runId").asLong()));
        mvc.perform(post("/api/benchmarks/runs/" + runId + "/retry")).andExpect(status().isConflict());
    }

    @Test
    void quarterRuleBlocksValidationThenAdminValidates() throws Exception {
        long id = createBenchmark();
        addChallenge(id, "A", "OPTIMIZATION");
        String req = mvc.perform(post("/api/benchmarks/" + id + "/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"VALIDATE\"}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long reqId = json.readTree(req).get("id").asLong();
        mvc.perform(post("/api/requests/" + reqId + "/decision").contentType(MediaType.APPLICATION_JSON)
                .content("{\"accept\":true}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/requests/" + reqId + "/decision").header("X-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content("{\"accept\":true}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("QUARTER_RULE"));
    }

    @Test
    void safetyTestsAreSeededAndReportable() throws Exception {
        mvc.perform(get("/api/safety-tests")).andExpect(jsonPath("$", hasSize(6)));
        mvc.perform(post("/api/safety-tests/run").contentType(MediaType.APPLICATION_JSON)
                .content("{\"agentVersionId\":9}")).andExpect(status().isAccepted());
        mvc.perform(get("/api/safety-results").param("agentVersionId", "9"))
                .andExpect(jsonPath("$.results", hasSize(6)));
    }
}
