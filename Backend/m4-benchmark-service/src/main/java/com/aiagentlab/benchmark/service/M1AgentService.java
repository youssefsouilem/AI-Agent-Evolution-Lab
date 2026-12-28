package com.aiagentlab.benchmark.service;

import com.aiagentlab.benchmark.client.M1Client;
import com.aiagentlab.benchmark.domain.Benchmark;
import com.aiagentlab.benchmark.dto.AgentDTO;
import com.aiagentlab.benchmark.dto.AgentVersionDTO;
import com.aiagentlab.benchmark.repository.BenchmarkRepository;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Comme CandidateService de l'atelier : M4 appelle M1 avec Feign (synchrone) pour lire les agents. */
@Service
public class M1AgentService {

    @Autowired
    private M1Client m1Client;

    @Autowired
    private BenchmarkRepository benchmarkRepository;

    public List<AgentDTO> getAgents() {
        return m1Client.findAll();
    }

    public AgentDTO getAgentById(Long id) {
        return m1Client.findById(id);
    }

    public List<AgentVersionDTO> getVersions(Long agentId) {
        return m1Client.findVersions(agentId);
    }

    @Transactional(readOnly = true)
    public List<AgentDTO> getFavoriteAgents(Long benchmarkId) {
        Benchmark benchmark = benchmarkRepository.findById(benchmarkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Benchmark not found"));
        return benchmark.favoriteAgents.stream().map(m1Client::findById).collect(Collectors.toList());
    }

    @Transactional
    public void saveFavoriteAgent(Long benchmarkId, Long agentId) {
        Benchmark benchmark = benchmarkRepository.findById(benchmarkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Benchmark not found"));
        benchmark.favoriteAgents.add(agentId);
        benchmarkRepository.save(benchmark);
    }
}
