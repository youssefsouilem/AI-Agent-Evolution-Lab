# Diagrammes de séquence

Ces 7 diagrammes suivent le code de la branche `develop`. GitHub les affiche directement. Les images PNG du même dossier servent pour le rapport et la présentation.

| Nº | Diagramme | Services | Communication |
|---|---|---|---|
| 1 | [Connexion et appel sécurisé](#1-connexion-et-appel-sécurisé) | Site, Keycloak, Gateway | OAuth2 / JWT |
| 2 | [Exécution d'un agent avec un outil](#2-exécution-dun-agent-avec-un-outil) | M1, M2 | OpenFeign + RabbitMQ |
| 3 | [Mission et contrôle des anomalies](#3-mission-et-contrôle-des-anomalies) | M3, M1, M6 | OpenFeign + REST |
| 4 | [Benchmark d'un agent](#4-benchmark-dun-agent) | M4, M1 | OpenFeign + RabbitMQ |
| 5 | [Optimisation avec Optuna](#5-optimisation-avec-optuna) | M5, M4, M1 | OpenFeign + REST |
| 6 | [Événements vers M7](#6-événements-vers-m7) | M1, M2, M4, M5, M7 | RabbitMQ |
| 7 | [Démarrage et configuration](#7-démarrage-et-configuration) | Config Server, Eureka | Spring Cloud |

**Lire les flèches :** trait plein = appel ; trait pointillé = réponse ; flèche ouverte `-)` = message asynchrone, l'émetteur n'attend pas.

Dans les diagrammes 2 à 5, le site passe toujours par la Gateway avec son jeton. Pour simplifier, la vérification du jeton est montrée seulement dans le diagramme 1.

## 1. Connexion et appel sécurisé

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant F as Site React
    participant K as Keycloak
    participant G as API Gateway
    participant E as Eureka
    participant M as Microservice

    U->>F: ouvre le site
    F->>K: redirige vers la connexion (code + PKCE)
    alt compte du projet
        U->>K: identifiant et mot de passe
    else compte Google (si configuré)
        U->>K: « Se connecter avec Google »
    end
    K-->>F: code d'autorisation
    F->>K: échange le code
    K-->>F: jeton JWT (utilisateur + rôles)

    F->>G: requête + Authorization: Bearer JWT
    opt première vérification
        G->>K: lit les clés publiques
        K-->>G: clés
    end
    alt jeton absent, faux ou expiré
        G-->>F: 401
    else jeton valide
        G->>E: où est ce service ?
        E-->>G: son adresse
        G->>M: requête + le même JWT
        Note over M: revérifie le jeton et le rôle
        alt rôle insuffisant
            M-->>G: 403
        else autorisé
            M-->>G: réponse
        end
        G-->>F: la même réponse
    end
```

## 2. Exécution d'un agent avec un outil

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    participant F as Site (via Gateway)
    participant M1 as M1 Agents
    participant L as LLM (Gemini, Groq...)
    participant M2 as M2 MCP & Sécurité
    participant S as Serveur MCP
    participant R as RabbitMQ

    F->>M1: POST /api/agents/{id}/execute
    Note over M1: enregistre l'exécution (H2)
    M1->>M2: GET /api/tools (outils de l'agent)
    M2-->>M1: liste des outils
    M1->>L: consigne + question + outils
    L-->>M1: « j'ai besoin de cet outil »
    M1->>M2: POST /api/tools/{id}/execute
    M2->>M1: GET /api/agents/{id}
    M1-->>M2: l'agent est bien à cet utilisateur
    Note over M2: vérifie le droit de l'agent
    alt droit refusé
        M2-)R: TOOL_ACCESS_DENIED
        M2-->>M1: 403
        M1->>L: « outil non autorisé »
    else droit accordé
        M2->>S: tools/call
        S-->>M2: résultat
        M2-)R: TOOL_EXECUTED
        M2-->>M1: résultat
        M1->>L: résultat de l'outil
    end
    L-->>M1: réponse finale
    Note over M1: enregistre la réponse et l'événement
    M1-->>F: 200 réponse, tokens, durée
    M1-)R: AGENT_EXECUTED
```

## 3. Mission et contrôle des anomalies

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    participant F as Site (via Gateway)
    participant M3 as M3 Missions
    participant LG as Moteur LangGraph
    participant M1 as M1 Agents
    participant M6 as M6 Anomalies
    participant IA as Isolation Forest

    F->>M3: POST /api/missions/{id}/execute
    Note over M3: vérifie le workflow (MySQL)
    M3-->>F: 202 exécution en attente
    M3->>LG: POST /api/orchestrator/execute
    loop chaque étape de la mission
        LG->>M1: POST /api/agents/{id}/execute
        M1-->>LG: réponse, tokens
    end
    LG-->>M3: résultat et mesures

    loop chaque étape d'agent
        M3->>M6: POST /api/anomaly-checks (durée, tokens, essais)
        Note over M6: règles (échec, trop d'essais, lenteur, tokens)
        opt aucune règle ne se déclenche
            M6->>IA: POST /score
            IA-->>M6: score d'anomalie
        end
        M6-->>M3: gravité, raison, bloquant ou non
    end

    alt anomalie bloquante
        Note over M3: BLOCKED, résultat non publié
    else rien de bloquant
        Note over M3: APPROVED, résultat publié
    else M6 ne répond pas
        Note over M3: PENDING_MONITORING, à vérifier plus tard
    end
    F->>M3: GET /api/executions/{id}
    M3-->>F: statut et résultat
```

## 4. Benchmark d'un agent

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    participant F as Site (via Gateway)
    participant M4 as M4 Benchmark
    participant M1 as M1 Agents
    participant J as Juge (Gemini)
    participant R as RabbitMQ

    F->>M4: POST /api/benchmarks/runs
    M4-->>F: 202 runId
    Note over M4: la suite se fait en arrière-plan
    loop chaque défi
        M4->>M1: POST /api/agents/{id}/execute
        Note over M4,M1: nouvel essai si M1 est absent ou trop lent
        M1-->>M4: réponse, tokens, durée
        alt défi JSON
            Note over M4: vérifie le format et les clés
        else défi à mots-clés
            M4->>J: la réponse est-elle correcte ?
            J-->>M4: oui ou non
        end
    end
    Note over M4: score = réussite + vitesse + économie
    M4->>M1: tests de sécurité
    M1-->>M4: réponses
    M4-)R: SAFETY_TEST_COMPLETED
    Note over M4: manche COMPLETED (MySQL)
    M4-)R: BATTLE_EVALUATED
    F->>M4: GET /api/benchmarks/runs/{runId}
    M4-->>F: score et note de sécurité
```

## 5. Optimisation avec Optuna

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    participant F as Site (via Gateway)
    participant M5 as M5 Optimisation
    participant O as Moteur Optuna
    participant M4 as M4 Benchmark
    participant M1 as M1 Agents
    participant R as RabbitMQ

    F->>M5: POST /api/optimizations
    M5->>M1: réglages de la version de départ
    M1-->>M5: réglages et limites
    M5->>M4: ce jeu de tests est-il prêt ?
    M4-->>M5: oui
    M5-->>F: 202 étude PENDING
    M5-)R: OPTIMIZATION_CREATED

    M5->>O: crée l'étude
    loop chaque essai (essai 0 = réglages de départ)
        M5->>O: ask
        O-->>M5: réglages à tester
        M5->>M4: POST /api/benchmarks/runs + réglages
        M4-->>M5: 202 runId
        M4->>M1: exécute l'agent avec ces réglages
        M1-->>M4: réponses
        loop chaque seconde
            M5->>M4: GET /api/benchmarks/runs/{runId}
        end
        M4-->>M5: score et sécurité
        M5->>O: tell (score)
    end

    Note over M5,M4: Confirmation sur des questions jamais vues
    M5->>M4: meilleurs réglages (3 fois), départ (3 fois)
    M4-->>M5: scores confirmés
    Note over M5: étude COMPLETED (PostgreSQL)
    M5-)R: OPTIMIZATION_COMPLETED

    F->>M5: POST /api/optimizations/{id}/apply
    M5->>M1: POST /api/agents/{id}/versions
    M1-->>M5: 201 nouvelle version
    M5-->>F: version créée
    M5-)R: OPTIMIZATION_APPLIED
```

## 6. Événements vers M7

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    participant P as M1, M2, M4 ou M5
    participant DB as Base du service
    participant R as RabbitMQ
    participant M7 as M7 Analyse
    participant MG as MongoDB
    participant F as Site (via Gateway)

    alt M1 et M5 (outbox)
        P->>DB: enregistre l'événement
        P-)R: l'envoie quelques secondes après
        opt RabbitMQ arrêté
            Note over P,DB: gardé en base, renvoyé après
        end
    else M2 et M4 (envoi direct)
        P-)R: envoie l'événement
        opt RabbitMQ arrêté
            Note over P: avertissement dans les logs, le service continue
        end
    end
    Note over R: agent.events, m2.events, m5.events, benchmarkQueue
    R-)M7: distribue le message
    M7->>MG: enregistre (les doublons sont ignorés)
    M7-->>R: ack

    F->>M7: GET /m7/api/history
    M7->>MG: cherche les événements de l'utilisateur
    MG-->>M7: événements
    M7-->>F: historique
```

## 7. Démarrage et configuration

```mermaid
%%{init: {'theme':'base','fontFamily':'Arial','sequence':{'actorFontFamily':'Arial','messageFontFamily':'Arial','noteFontFamily':'Arial'},'themeVariables':{'actorBkg':'#F7E4DF','actorBorder':'#C4705F','actorTextColor':'#4A2B22','actorLineColor':'#C9B3A8','signalColor':'#5A3A2E','signalTextColor':'#3A2A24','noteBkgColor':'#FDEFD8','noteBorderColor':'#E0A94B','noteTextColor':'#4A2B22','labelBoxBkgColor':'#E6EAD9','labelBoxBorderColor':'#8C9A66','labelTextColor':'#3A2A24','loopTextColor':'#3A2A24','sequenceNumberColor':'#FFFFFF','fontFamily':'Arial'}}}%%
sequenceDiagram
    autonumber
    actor A as Administrateur
    participant C as Config Server
    participant E as Eureka
    participant M as Microservice (M1 à M6)
    participant G as API Gateway

    M->>C: au démarrage : ma configuration ?
    alt Config Server disponible
        C-->>M: application.properties + fichier du service
    else Config Server arrêté
        Note over M: garde ses valeurs locales
    end
    M->>E: s'inscrit avec son nom et son adresse
    loop toutes les 30 secondes
        M->>E: « je suis vivant »
        G->>E: liste des services
        E-->>G: noms et adresses
    end

    Note over A,C: Changer une valeur sans redémarrer
    A->>C: modifie le fichier du service
    A->>M: POST /actuator/refresh (rôle ADMIN)
    M->>C: relit la configuration
    C-->>M: nouvelles valeurs
    M-->>A: liste des valeurs changées
```
