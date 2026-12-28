package tn.esprit.mission.dto;

import java.time.Instant;
import tn.esprit.mission.enums.*;

/** Réponse REST : aucune annotation de persistance, comme les DTO du TP. */
public class MissionStepResponse {
    private final Double positionX;
    private final Double positionY;
    private final Integer maxRetries;
    private final String conditionVariable;
    private final String conditionOperator;
    private final Double conditionExpected;
    private final Double conditionSampleValue;
    private final String agentRole;
    private final Long id;
    private final Long missionId;
    private final String name;
    private final Integer stepOrder;
    private final NodeType nodeType;
    private final String agentId;
    private final String agentVersionId;
    private final String instruction;
    private final String inputMapping;
    private final String expectedOutput;

    public MissionStepResponse(Double positionX, Double positionY, Integer maxRetries, String conditionVariable, String conditionOperator, Double conditionExpected, Double conditionSampleValue, String agentRole, Long id, Long missionId, String name, Integer stepOrder, NodeType nodeType, String agentId, String agentVersionId, String instruction, String inputMapping, String expectedOutput) {
        this.positionX = positionX;
        this.positionY = positionY;
        this.maxRetries = maxRetries;
        this.conditionVariable = conditionVariable;
        this.conditionOperator = conditionOperator;
        this.conditionExpected = conditionExpected;
        this.conditionSampleValue = conditionSampleValue;
        this.agentRole = agentRole;
        this.id = id;
        this.missionId = missionId;
        this.name = name;
        this.stepOrder = stepOrder;
        this.nodeType = nodeType;
        this.agentId = agentId;
        this.agentVersionId = agentVersionId;
        this.instruction = instruction;
        this.inputMapping = inputMapping;
        this.expectedOutput = expectedOutput;
    }
    public Double getPositionX() { return positionX; }
    public Double getPositionY() { return positionY; }
    public Integer getMaxRetries() { return maxRetries; }
    public String getConditionVariable() { return conditionVariable; }
    public String getConditionOperator() { return conditionOperator; }
    public Double getConditionExpected() { return conditionExpected; }
    public Double getConditionSampleValue() { return conditionSampleValue; }
    public String getAgentRole() { return agentRole; }
    public Long getId() { return id; }
    public Long getMissionId() { return missionId; }
    public String getName() { return name; }
    public Integer getStepOrder() { return stepOrder; }
    public NodeType getNodeType() { return nodeType; }
    public String getAgentId() { return agentId; }
    public String getAgentVersionId() { return agentVersionId; }
    public String getInstruction() { return instruction; }
    public String getInputMapping() { return inputMapping; }
    public String getExpectedOutput() { return expectedOutput; }
}
