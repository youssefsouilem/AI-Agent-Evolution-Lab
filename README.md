# AI Agent Evolution Lab

A platform to create, orchestrate, evaluate, optimize and supervise AI agents.

ESPRIT, 2026-2027. Seven microservices, one React website, one shared infrastructure.

## Problem and solution

**Problem.** In a company, several AI agents can coexist without clear coordination. Teams need to know how to configure them, make them collaborate, measure their quality, and detect unusual technical behaviour *before* a result is published to the user.

**Solution.** One platform where a user can:

- create and version AI agents (M1) and secure the tools they may use (M2);
- build multi-agent missions with an AI Router and a LangGraph workflow (M3);
- benchmark agent quality and safety with reproducible test sets (M4);
- search for better agent settings with Optuna (M5);
- get an anomaly diagnostic before the final answer is published (M6);
- keep and analyse the history of events (M7).

**Demo use case: customer complaint handling.** One agent analyses a complaint, another drafts a reply, and a Reviewer agent checks it. M6 then checks the execution metrics, and M3 decides whether the answer is published. M4 and M5 are separate activities and are not triggered for every complaint.

## Architecture

![Architecture](Documentation/Diagrams/Architecture%20globale.png)

**Stack:** Spring Boot, Python (FastAPI), React, Spring Cloud Gateway, Eureka, Config Server, OpenFeign, RabbitMQ, Keycloak, Docker Compose.

- **React** is the single website for users and administrators.
- The website sends every request to the **API Gateway**. It checks the JWT issued by **Keycloak** and routes the request.
- **Eureka** lists the services. **Config Server** centralizes their configuration ([guide](Documentation/Config-Server.md)).
- Services call each other with **REST / OpenFeign**, and send their events to **RabbitMQ**.
- Each service owns its database. No service reads another service's database.

**Sequence diagrams:** [7 scenarios, from login to optimization](Documentation/Diagrams/Diagrammes%20de%20sequence/README.md).

### Synchronous calls (REST)

| Caller → called | Purpose |
|---|---|
| M1 → M2 | List the tools of an agent, execute a tool |
| M2 → M1 | Check that the agent exists and belongs to the user |
| M3 → M1 | Agent catalogue, execution of each mission step |
| M3 → M6 | Anomaly diagnostic before publication |
| M4 → M1 | Run an agent on the test cases |
| M5 → M4 | Get the score of a candidate configuration |
| M5 → M1 | Read the settings of an agent, save the best configuration as a new version |

### Asynchronous events (RabbitMQ)

| Sender | Exchange or queue | Main events | Read by M7 |
|---|---|---|---|
| M1 | `agent.events` | `AGENT_CREATED`, `AGENT_EXECUTED`, `AGENT_EXECUTION_FAILED` | Yes |
| M2 | `m2.events` | `TOOL_EXECUTED`, `TOOL_ACCESS_DENIED`, `TOOL_PERMISSIONS_UPDATED` | Yes |
| M3 | `mission.events` | `MISSION_CREATED`, `MISSION_COMPLETED`, `MISSION_FAILED` | Yes |
| M4 | `benchmarkQueue` | `BATTLE_EVALUATED`, `SAFETY_TEST_COMPLETED` | Yes |
| M5 | `m5.events` | `OPTIMIZATION_CREATED`, `OPTIMIZATION_COMPLETED`, `OPTIMIZATION_APPLIED` | Yes |
| M6 | `m6.events` | `ANOMALY_DETECTED` | Yes |

## Team

| Member | Service | Responsibility |
|---|---|---|
| Ouday Chebbi | M1: Agents | Create, configure, version and run agents |
| Anaghim Dareaoui | M2: MCP & Security | Tools, permissions, access control and refusals |
| Souleima Belghith | M3: Missions | Missions, AI Router, LangGraph orchestration, final decision |
| Maram Ben Rhim | M4: Benchmark & Safety | Test sets, evaluation runs, reproducible scores |
| Roua Ouerfelli | M5: Optuna Optimization | Candidate configurations, studies, trials, best configuration |
| Youssef Souilem | M6: Anomaly Detection | Execution metrics analysis, severity, diagnostic before publication |
| Whole team | M7: Analytics & Audit | Event history, comparisons, knowledge graph |

## Services, ports and databases

| Service | Folder in `Backend/` | Port | Database |
|---|---|---|---|
| Config Server | `config-server` | 8888 | - |
| Eureka | `eureka-server` | 8761 | - |
| API Gateway | `api-gateway` | **8089** | - |
| M1 | `m1-agent-service` | 8081 | H2 (file) |
| M2 | `m2-mcp-security-service` | 8082 | MySQL |
| M3 | `m3-mission-service` | 8083 | MySQL |
| M4 | `m4-benchmark-service` | 8084 | MySQL |
| M5 | `m5-optimization-service` | 8085 | PostgreSQL |
| M6 | `m6-anomaly-detection` | 8086 | H2 (file) |
| M7 | `m7-analytics-service` | 8087 | MongoDB |

| Python engine | Folder in `Backend/` | Port |
|---|---|---|
| M3: LangGraph | `m3-mission-service/ai-engine` | 8093 |
| M5: Optuna | `ai-services/optimization-engine` | 8090 |
| M6: Isolation Forest | `ai-services/m6-anomaly-engine` | 8000 |

| Shared tool | Port |
|---|---|
| Website (React) | 5173 |
| Keycloak | 8180 |
| RabbitMQ | 5672, management page 15672 |
| Prometheus | 9090 |
| Grafana | 3000 |

## Getting started (Windows, PowerShell)

**Needed:** Git and Docker Desktop (Docker Compose 2.20 or newer).

Run every command from the project root.

### 1. Get the project

```powershell
git clone https://github.com/youssefsouilem/AI-Agent-Evolution-Lab.git
cd AI-Agent-Evolution-Lab
Copy-Item .env.example .env
```

### 2. Fill in `.env`

This file holds your keys. It is ignored by Git: never commit it.

```properties
GEMINI_API_KEY=your-key
GROQ_API_KEY=your-key
M5_CLIENT_SECRET=m5-secret-change-me
```

### 3. Start everything

```powershell
docker compose up -d --build
```

This starts the website, Keycloak, the Gateway, Eureka, Config Server, RabbitMQ, M1 to M7, their databases and their Python engines. The first build takes several minutes. Then open http://localhost:5173.

```powershell
docker compose ps
docker compose logs -f m5-optimization-service
```

The list of files is in [docker-compose.yml](docker-compose.yml). Each service keeps its own file in `Infrastructure/`.

### 4. Automatic missions (optional)

The "Automatic AI" mode of M3 needs an agent that plans the missions. Create an active agent in M1 with a Groq model, then add its ids to `.env` and run `docker compose up -d m3`:

```properties
M3_AI_ROUTER_AGENT_ID=agent-id
M3_AI_ROUTER_VERSION_ID=version-id
```

Only the owner of this agent can use the automatic mode. The other modes work without it.

### 5. Stop

```powershell
docker compose stop
```

The data stays in the Docker volumes. Do not use `docker compose down -v`: it deletes them.

## Test accounts

| User | First password | Role |
|---|---|---|
| `roua` | `roua-temp-change-me` | USER |
| `maram` | `maram-temp-change-me` | USER |
| `root` | `root-temp-change-me` | ADMIN |

Keycloak asks for a new password at the first login. A new user can also create an account with **Register** on the login page. These accounts are for the local demo only.

## Useful addresses

| Page | Address |
|---|---|
| Website | http://localhost:5173 |
| Swagger of all services | http://localhost:8089/swagger-ui.html |
| Eureka | http://localhost:8761 |
| Configuration of a service | http://localhost:8888/m5-optimization-service/default |
| Keycloak console | http://localhost:8180 (`admin` / `admin-change-me`) |
| RabbitMQ | http://localhost:15672 (`guest` / `guest`) |
| Grafana: M5 dashboard | http://localhost:3000 (read without login) |
| Prometheus | http://localhost:9090 |

**Postman:** [one collection for the whole project](Documentation/Postman/AI-Agent-Evolution-Lab.postman_collection.json) (M1 to M7 through the Gateway, 401 and 403 included). Put the passwords in its variables, then run the folders in order. Detailed collections: [M2](Backend/m2-mcp-security-service/postman/M2-MCP-Security.postman_collection.json), [M3](Documentation/M3/M3-Validation.postman_collection.json), [M5](Backend/m5-optimization-service/postman/M5-Optimisation.postman_collection.json).

## Demo scenario: customer complaint

1. **Login** through Keycloak as a user.
2. **M1:** create the agents `Analyzer`, `Writer` and `Reviewer`, and pick an LLM for each.
3. **M2:** register a tool and set its permission. An unauthorized call is refused and logged (`TOOL_ACCESS_DENIED`).
4. **M3:** build a mission and submit the complaint. M3 calls M1 for each step.
5. **M6:** M3 sends the metrics of each step to `POST /api/anomaly-checks`.
6. **M3 decision:** nothing blocking → `APPROVED`, the answer is published. Blocking anomaly → `BLOCKED`. M6 does not answer → `PENDING_MONITORING`, the answer waits for a check.
7. **M4:** run a benchmark on a test set and read the score.
8. **M5:** launch an Optuna study. It calls M4 for each trial, confirms the best settings on unseen questions, then creates a new version in M1.
9. **M7:** open the event history.

Example of an M3 → M6 request:

```json
{ "executionId": 45, "agentId": 12, "agentVersionId": 30, "durationMs": 45000,
  "tokensUsed": 3500, "retryCount": 0, "executionStatus": "SUCCESS" }
```

Main fields of the answer (more than 30 seconds: slow, but not blocking):

```json
{ "anomalyDetected": true, "severity": "MINOR", "reason": "HIGH_LATENCY", "blocking": false, "source": "RULE" }
```

## When a service is down

| Failure | What happens |
|---|---|
| Config Server | Services start with their local values |
| M1 | M2 refuses to execute a tool (503). M4 tries again, then marks the run as `ERROR` |
| M4 | M5 loses the trial and continues. After 3 failures in a row, the study is `FAILED` and can be restarted |
| M6 | The mission stays in `PENDING_MONITORING`: the answer is not published |
| M7 | The other services continue. RabbitMQ keeps the messages until M7 is back |
| RabbitMQ | M1, M3, M5 and M6 keep their events in their database and send them later. M2 and M4 write a warning and continue |

## Differences from the first design (validation 1)

The seven services, their responsibilities and their databases did not change. These points did:

| Planned in validation 1 | Delivered | Reason |
|---|---|---|
| M3 → M6: `POST /api/anomalies/detect` | `POST /api/anomaly-checks` | The diagnostic is saved, so it can be read again and linked to an alert |
| M6 can ask M1 for more details about a version | M6 only uses the metrics sent by M3 | M3 already sends the duration, tokens, retries and status. One call less, and M6 still answers if M1 is down |
| M7 only reads events (`/api/events`, `/api/analytics/summary`) | M7 is a Python service with a history, a knowledge graph and a question assistant (`/m7/api/...`) | Events are easier to understand when they are linked, and an answer always shows its evidence |
| One RabbitMQ exchange `evolution.events` for everyone | Each service has its own exchange or queue (see [Asynchronous events](#asynchronous-events-rabbitmq)) | Each member can change their messages without breaking the others |
| Broker acknowledgement and retry | M1, M3, M5 and M6 also save each event in their database before sending it (outbox) | No event is lost when RabbitMQ is down |
| M5 → M4: Resilience4j | Timeout and 3 attempts written in M5 (`client/Http.java`), then a controlled error | The need was small: one library less, and the same behaviour |
| M5: create, read, apply and delete a study | Also edit, rename, cancel and restart a study | Needed for a complete CRUD |
| MLflow to follow the Optuna trials | Ready in the Optuna engine, but not started | The trials are already saved in PostgreSQL and shown on the website |

**Added since validation 1:** sequence diagrams, account creation on the login page, automatic tests of M5 with GitHub Actions, monitoring of M5 with Prometheus and Grafana, and the whole project in one `docker compose up`.

## Repository structure

```
AI-Agent-Evolution-Lab/
├── Backend/            microservices, Python engines, Gateway, Eureka, Config Server
├── Frontend/           React website
├── Infrastructure/     Docker Compose files, Keycloak realm
├── Documentation/      diagrams, Postman, Config Server guide, Keycloak realm, presentation
├── .github/workflows/  automatic tests of M5
├── docker-compose.yml  starts the whole project
├── .env.example        list of the variables, without secrets
├── start-all.ps1       start services on the PC, without Docker
└── stop-all.ps1        stop them
```

Service guides: [M1](Backend/m1-agent-service/README.md), [M2](Backend/m2-mcp-security-service/README.md), [M3](Backend/m3-mission-service/README.md), [M4](Backend/m4-benchmark-service/README.md), [M5](Backend/m5-optimization-service/README.md), [M7](Backend/m7-analytics-service/README.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).
