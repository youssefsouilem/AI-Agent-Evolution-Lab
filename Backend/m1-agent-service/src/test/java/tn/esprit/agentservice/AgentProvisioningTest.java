package tn.esprit.agentservice;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.agentservice.config.CurrentUser;
import tn.esprit.agentservice.dto.ProvisionAgentsRequest;
import tn.esprit.agentservice.exception.AgentQuotaExceededException;
import tn.esprit.agentservice.exception.ConflictException;
import tn.esprit.agentservice.repository.*;
import tn.esprit.agentservice.service.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:provisioning;DB_CLOSE_DELAY=-1", "spring.jpa.hibernate.ddl-auto=create-drop", "m1.outbox.poll-interval-ms=3600000", "OPENROUTER_API_KEY=non-secret-test-key"})
@ActiveProfiles("dev")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class AgentProvisioningTest {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired AgentProvisioningService service;
    @Autowired UserQuotaService quotas;
    @Autowired AgentRepository agents;
    @Autowired AgentProvisioningBatchRepository batches;

    private ProvisionAgentsRequest.Blueprint spec(String key) {
        return new ProvisionAgentsRequest.Blueprint(key,"Specialist "+key,"Specialized role", "You are a specialist in "+key,"openrouter","openai/gpt-4o-mini");
    }
    private ProvisionAgentsRequest request() {return new ProvisionAgentsRequest(UUID.randomUUID(),List.of(spec("planner"),spec("reviewer")));}
    @Test void httpAcceptsTenAgentsAndRejectsElevenWithoutPartialCreation() throws Exception {
        String owner="ten-"+UUID.randomUUID();quotas.setOverride(owner,20,"test");
        var specs=java.util.stream.IntStream.range(0,10).mapToObj(i->spec("role"+i)).toList();
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/agents/provision")
            .header("X-Dev-User",owner).header("X-Dev-Role","USER")
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(new ProvisionAgentsRequest(UUID.randomUUID(),specs))))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.role9.agentVersionId").isString());
        assertEquals(10,agents.findByOwnerId(owner).size());
        var excessive=java.util.stream.IntStream.range(0,11).mapToObj(i->spec("extra"+i)).toList();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/agents/provision")
            .header("X-Dev-User",owner).header("X-Dev-Role","USER")
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(new ProvisionAgentsRequest(UUID.randomUUID(),excessive))))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        assertEquals(10,agents.findByOwnerId(owner).size());
    }
    @Test void httpResponseContainsActualIdsRatherThanJacksonMetadata() throws Exception {
        String owner="http-"+UUID.randomUUID();quotas.setOverride(owner,2,"test");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/agents/provision")
            .header("X-Dev-User",owner).header("X-Dev-Role","USER")
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(request())))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.planner.agentId").isString())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.reviewer.agentVersionId").isString())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.nodeType").doesNotExist());
    }
    @Test void createsActiveVersionsAndRepeatedConfirmationIsIdempotent() {
        String owner="batch-"+UUID.randomUUID();quotas.setOverride(owner,2,"test");
        var request=request();var actor=new CurrentUser(owner,false);
        var first=service.provision(request,actor);var second=service.provision(request,actor);
        assertEquals(first,second);assertEquals(2,agents.findByOwnerId(owner).size());
        assertTrue(first.path("planner").path("agentVersionId").asLong()>0);
        var fresh=service.provision(new ProvisionAgentsRequest(UUID.randomUUID(),request.agents()),actor);
        assertEquals(first,fresh);assertEquals(2,agents.findByOwnerId(owner).size());
        assertThrows(ConflictException.class,()->service.provision(new ProvisionAgentsRequest(request.proposalId(),List.of(spec("changed"))),actor));
    }
    @Test void quotaFailureRollsBackEntireBatchEvenForAdministrator() {
        for(boolean admin:List.of(false,true)) {
            String owner="quota-"+UUID.randomUUID();quotas.setOverride(owner,1,"test");var request=request();
            assertThrows(AgentQuotaExceededException.class,()->service.provision(request,new CurrentUser(owner,admin)));
            assertTrue(agents.findByOwnerId(owner).isEmpty());assertFalse(batches.existsById(owner+":"+request.proposalId()));
        }
    }
    @Test void invalidSecondModelDoesNotLeaveFirstAgentBehind() {
        String owner="invalid-"+UUID.randomUUID();quotas.setOverride(owner,3,"test");
        var invalid=new ProvisionAgentsRequest.Blueprint("bad","Bad","Role","Instructions","openrouter","not-a-configured-model");
        var request=new ProvisionAgentsRequest(UUID.randomUUID(),List.of(spec("good"),invalid));
        assertThrows(RuntimeException.class,()->service.provision(request,new CurrentUser(owner,false)));
        assertTrue(agents.findByOwnerId(owner).isEmpty());assertFalse(batches.existsById(owner+":"+request.proposalId()));
    }
    @Test void simultaneousConfirmationsDoNotDuplicateAgents() throws Exception {
        String owner="parallel-"+UUID.randomUUID();quotas.setOverride(owner,2,"test");var request=request();
        var pool=Executors.newFixedThreadPool(2);
        try {
            var results=pool.invokeAll(List.of(
                ()->service.provision(request,new CurrentUser(owner,false)),
                ()->service.provision(request,new CurrentUser(owner,false))));
            assertEquals(results.get(0).get(),results.get(1).get());
            assertEquals(2,agents.findByOwnerId(owner).size());
        } finally {pool.shutdownNow();}
    }
}
