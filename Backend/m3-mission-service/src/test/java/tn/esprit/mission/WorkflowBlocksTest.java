package tn.esprit.mission;

import java.util.List;
import org.junit.jupiter.api.Test;
import tn.esprit.mission.dto.OrchestrationSettingsDto;
import tn.esprit.mission.entity.*;
import tn.esprit.mission.enums.NodeType;
import tn.esprit.mission.service.EngineWorkflowAdapter;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowBlocksTest {
    @Test void startInputsAndFinalFormatReachTheM1Stage() {
        var mission = new Mission(); mission.setId(1L); mission.setObjective("Mission objective");
        var start = step(1L, 0, NodeType.START); start.setInstruction("Answer in French"); start.setInputMapping("Budget: 500 EUR");
        var agent = step(2L, 1, NodeType.AGENT); agent.setInstruction("Suggest a programme"); agent.setAgentId("87"); agent.setAgentVersionId("317"); agent.setAgentRole("LLM");
        var end = step(3L, 2, NodeType.END); end.setExpectedOutput("Three key points");
        var result = new EngineWorkflowAdapter().convert(mission, 1L, List.of(start, agent, end), List.of(edge(1L, 2L), edge(2L, 3L)), new OrchestrationSettingsDto(2,300,30,30,2,true));
        assertTrue(result.instruction().contains("Budget: 500 EUR"));
        assertTrue(result.instruction().contains("Answer in French"));
        assertEquals(1, result.stages().size());
        assertEquals("87", result.stages().get(0).agentId());
        assertTrue(result.stages().get(0).instruction().contains("Three key points"));
    }
    @Test void existingSingleAgentWorkflowKeepsItsInstructions() {
        var mission = new Mission(); mission.setId(1L); mission.setObjective("Objective");
        var agent = step(1L,0,NodeType.AGENT); agent.setInstruction("Analyse");
        var result = new EngineWorkflowAdapter().convert(mission, 1L, List.of(agent), List.of(), new OrchestrationSettingsDto(2,300,30,30,2,true));
        assertEquals("Objective",result.instruction()); assertEquals("Analyse",result.stages().get(0).instruction());
    }
    private MissionStep step(Long id,int order,NodeType type) {var step=new MissionStep();step.setId(id);step.setStepOrder(order);step.setNodeType(type);return step;}
    private WorkflowEdge edge(Long source,Long target) {var edge=new WorkflowEdge();edge.setSourceStepId(source);edge.setTargetStepId(target);return edge;}
}
