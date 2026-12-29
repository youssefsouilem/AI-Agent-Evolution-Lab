# Contrat API M7 a implementer

Le mode connected exige les API ci-dessous. Le mode preview utilise uniquement l'adaptateur local.
Les collections peuvent renvoyer un tableau ou {items: [...]} ; l'interface compte et exporte
uniquement les donnees chargees. Ajouter une pagination serveur pour les gros historiques.

## Lecture

- GET /api/history?scope=mine : evenements autorises pour l’identité locale.
- GET /api/audit?scope=platform : audit global ADMIN.
- GET /api/relations?scope=mine|platform : {nodes: [...], edges: [...]}.
- GET /api/sources : configurations de collecte ADMIN.
- GET /api/reports?scope=mine|platform : rapports autorises.

Evenement : {id, source, type, occurredAt, correlationId?, executionId?, ownerId?,
score?, verdict?, status?, annotation?}. Aucun filtre obligatoire de mission.
Le parcours est une chronologie ; correlationId ou executionId permettent de suivre un meme parcours.
Sans correlation, l'ordre des dates ne doit jamais etre presente comme une causalite.
Noeud : {id, position?: {x,y}, data: {label, source, evidenceId, kind?}}.
Lien : {id, source: nodeId, target: nodeId, label, evidenceId?, data?: {evidenceId}}.

## Actions

- PATCH /api/audit/{eventId}/annotation : {annotation}. ADMIN ; trace source conservee.
- DELETE /api/history : {eventIds: [...], scope: platform}. ADMIN ; politique de retention obligatoire.
- POST /api/sources : {service, endpoint: /api/events, eventTypes: [...], enabled}. ADMIN.
- PUT /api/sources/{id} : meme corps ; DELETE /api/sources/{id}. ADMIN.
- POST /api/relations : {source, target, label, evidenceId, provenance: manual}. ADMIN.
- PUT /api/relations/{id} : meme corps ; DELETE /api/relations/{id}. ADMIN.
- POST /api/relations/rebuild : {}. ADMIN ; renvoyer seulement apres reconstruction pour le contrat actuel.
- POST /api/analysis : {question, scope} -> {id?, answer, evidence: [{eventId, summary}]}.
- POST /api/reports : {title, analysisId?, question, answer, evidence}.
- DELETE /api/reports/{id} : proprietaire ou ADMIN selon autorisations.

Les mutations peuvent repondre HTTP 204 ou avec du JSON. Ne pas simuler un succes
si une preuve ou une autorisation echoue.
Une source est une regle de collecte, pas la creation d'un microservice.

## Securite et donnees

L’API vérifie l’identité locale sur loopback et filtre les événements, entités, liens et preuves.
Scope n'est pas une autorisation. Verifier chaque identifiant de preuve et chaque extremite de lien.
Journaliser les actions ADMIN ; ne pas permettre de falsifier les evenements originaux.
