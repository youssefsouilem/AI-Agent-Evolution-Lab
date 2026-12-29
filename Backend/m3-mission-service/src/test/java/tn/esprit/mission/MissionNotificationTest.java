package tn.esprit.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import tn.esprit.mission.dto.MissionRequest;
import tn.esprit.mission.entity.Mission;
import tn.esprit.mission.enums.SelectionMode;
import tn.esprit.mission.producer.MissionProducer;
import tn.esprit.mission.repository.*;
import tn.esprit.mission.service.MissionService;

class MissionNotificationTest {
    final MissionRepository repository = mock(MissionRepository.class);
    final MissionProducer producer = mock(MissionProducer.class);
    final MissionRequest request = new MissionRequest("Rapport QA", "Rédiger un rapport de test", SelectionMode.MANUAL, 1, "qa");
    MissionService service(boolean enabled) {
        return new MissionService(repository, mock(MissionStepRepository.class), mock(WorkflowEdgeRepository.class),
            mock(MissionParticipantRepository.class), mock(MissionExecutionRepository.class), producer, enabled,
            mock(tn.esprit.mission.service.MissionEventPublisher.class));
    }

    @Test void sendsNotificationOnlyAfterSuccessfulSaveAndKeepsTheSavedRestResponse() {
        var saved = new Mission();saved.setId(31L);saved.setName("Rapport QA");
        when(repository.save(any())).thenReturn(saved);
        var response = service(true).create(request);
        assertEquals(saved.getId(), response.getId());
        assertEquals(saved.getName(), response.getName());
        assertFalse(response.getClass().isAnnotationPresent(jakarta.persistence.Entity.class));
        var order = inOrder(repository,producer);
        order.verify(repository).save(any());
        order.verify(producer).envoyerNotification("Nouvelle mission disponible : Rapport QA");
    }

    @Test void databaseFailureDoesNotPublishANonexistentMission() {
        when(repository.save(any())).thenThrow(new IllegalStateException("database unavailable"));
        assertThrows(IllegalStateException.class,()->service(true).create(request));
        verifyNoInteractions(producer);
    }

    @Test void isolatedModeSavesWithoutRequiringTheBroker() {
        when(repository.save(any())).thenAnswer(call->call.getArgument(0));
        var result=service(false).create(request);
        assertEquals("Rapport QA",result.getName());verifyNoInteractions(producer);
    }

    @Test void legacyNotificationFailureDoesNotDiscardSavedMission() {
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
        doThrow(new org.springframework.amqp.AmqpConnectException(new java.net.ConnectException("offline")))
            .when(producer).envoyerNotification(anyString());
        assertEquals("Rapport QA", service(true).create(request).getName());
    }
}
