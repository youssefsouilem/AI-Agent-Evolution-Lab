package tn.esprit.evolutionlab.m5.service;

import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tn.esprit.evolutionlab.m5.client.EngineClient;
import tn.esprit.evolutionlab.m5.client.M1Client;
import tn.esprit.evolutionlab.m5.client.M4Client;
import tn.esprit.evolutionlab.m5.config.M5Properties;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.repo.StudyRepository;
import tn.esprit.evolutionlab.m5.web.dto.HealthResponse;
import tn.esprit.evolutionlab.m5.web.dto.HealthResponse.Capacity;
import tn.esprit.evolutionlab.m5.web.dto.HealthResponse.Limits;
import tn.esprit.evolutionlab.m5.web.dto.HealthResponse.ServiceStatus;

import java.util.ArrayList;
import java.util.List;

/** État des services dont M5 dépend (écran admin "Services"). Même forme que la maquette du frontend. */
@Service
public class HealthService {
    private final M1Client m1;
    private final M4Client m4;
    private final EngineClient engine;
    private final StudyRepository studies;
    private final OutboxService outbox;
    private final ObjectProvider<ConnectionFactory> rabbit;
    private final M5Properties props;

    public HealthService(M1Client m1, M4Client m4, EngineClient engine, StudyRepository studies, OutboxService outbox,
                         ObjectProvider<ConnectionFactory> rabbit, M5Properties props) {
        this.m1 = m1;
        this.m4 = m4;
        this.engine = engine;
        this.studies = studies;
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.props = props;
    }

    private static ServiceStatus svc(String key, String name, String status, String detail) {
        return new ServiceStatus(key, name, status, detail);
    }

    public HealthResponse report() {
        List<ServiceStatus> list = new ArrayList<>();
        list.add(svc("M5", "Service d'optimisation (M5)", "UP", "Lance et suit les optimisations."));
        list.add(engine.ping() ? svc("ENGINE", "Moteur d'optimisation (Optuna)", "UP", "Propose les réglages à tester.")
                : svc("ENGINE", "Moteur d'optimisation (Optuna)", "DOWN", "Ne répond plus."));
        list.add(m4.ping() ? svc("M4", "Service de test (M4)", "UP", "Teste les agents et donne les scores.")
                : svc("M4", "Service de test (M4)", "DOWN", "Ne répond plus."));
        list.add(m1.ping() ? svc("M1", "Service des agents (M1)", "UP", "Fournit les agents, leurs versions et leurs réglages.")
                : svc("M1", "Service des agents (M1)", "DOWN", "Ne répond plus."));
        list.add(rabbitStatus());
        list.add(dbStatus());
        if (props.mlflowUrl() != null && !props.mlflowUrl().isBlank()) list.add(mlflowStatus());

        Capacity capacity = new Capacity(studies.countByStatus(StudyStatus.RUNNING), props.maxConcurrent(),
                studies.countByStatus(StudyStatus.PENDING));
        Limits limits = new Limits(1, props.maxConcurrent(), 5, 100, 120);
        return new HealthResponse(list, capacity, limits);
    }

    private ServiceStatus rabbitStatus() {
        String name = "Journal des événements (M7)";
        long pending = outbox.pending();
        ConnectionFactory cf = rabbit.getIfAvailable();
        if (!props.outboxEnabled() || cf == null) return svc("M7", name, "UP", "Envoi désactivé.");
        try (Connection c = cf.createConnection()) {
            if (pending > 0) return svc("M7", name, "DEGRADED", pending + " message(s) en attente d'envoi.");
            return svc("M7", name, "UP", "Reçoit les événements d'optimisation.");
        } catch (Exception e) {
            return svc("M7", name, "DOWN", pending + " message(s) gardés en attente. Rien n'est perdu.");
        }
    }

    private ServiceStatus dbStatus() {
        try {
            studies.count();
            return svc("DB", "Base de données", "UP", "Stocke les études, les essais et l'état de la recherche.");
        } catch (Exception e) {
            return svc("DB", "Base de données", "DOWN", "Ne répond plus.");
        }
    }

    private ServiceStatus mlflowStatus() {
        String name = "Suivi des essais (MLflow)";
        try {
            RestClient.create().get().uri(props.mlflowUrl() + "/health").retrieve().toBodilessEntity();
            return svc("MLFLOW", name, "UP", "Historique détaillé de chaque essai, avec courbes et comparaisons.");
        } catch (Exception e) {
            return svc("MLFLOW", name, "DOWN", "Ne répond plus. Les optimisations continuent sans lui.");
        }
    }
}
