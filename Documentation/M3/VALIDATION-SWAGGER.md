# Vérification réelle Swagger et API M3

## Complément : exactitude du contrat OpenAPI

Les opérations d'exécution et de reprise documentent désormais `202 Accepted` avec le schéma de réponse, au lieu du `200` implicite. Les refus `401` et `403` sont déclarés pour les 24 opérations. Les erreurs de validation, ressources absentes, conflits et dépendances distantes sont ajoutées selon l'opération, avec `ProblemDetail` pour les erreurs des controllers. Les refus des filtres de sécurité peuvent avoir un corps vide. La génération du contrat fait l'objet d'un test de non-régression dans `SecurityApiTest`.

Un `202` signifie que la demande est acceptée : le résultat final et les erreurs éventuelles du traitement en arrière-plan se consultent dans l'exécution, pas dans le corps initial comme un succès déjà terminé.

Branche locale : `fix/m3-swagger-validation`. Aucun commit ni push effectué pendant cette vérification.

## Résultat et portée

- Le portail Swagger charge le contrat M3 et ses 24 opérations, sans erreur de chargement.
- 48 contrôles HTTP réels couvrent les 24 opérations publiées : résultats attendus obtenus.
- 4 contrôles HTTP complémentaires après la correction des droits M6 : propriétaire 200, autre propriétaire 403, exécution absente 404, administrateur 200.
- 107 tests Java M3 réussis, aucun échec, erreur ou test ignoré.
- 8 tests Gateway réussis, aucun échec, erreur ou test ignoré.
- Les appels HTTP passent par la Gateway commune `http://localhost:8089/m3`, avec de vrais JWT Keycloak. Les appels M1, moteur Python et M6 ne sont pas simulés.
- Vérification visuelle effectuée : chargement du contrat, liste des opérations, formulaire Authorize, ouverture de la connexion Keycloak. Les 24 opérations n’ont pas encore été rejouées une par une avec les boutons Swagger : la connexion utilisateur à cette fenêtre reste nécessaire.

## Erreurs corrigées

1. Le schéma `/docs/m3` répondait 401 : Swagger ne pouvait pas charger sa propre définition avant Authorize. `SecurityConfig.java` permet maintenant la lecture du schéma ; les API métier exigent toujours un JWT valide et les routes administrateur leur rôle.
2. `OpenApiConfig.java` conserve le Bearer et propose aussi Authorization Code + PKCE. La Gateway définit le client public et le callback ; le client commun Keycloak autorise exactement ce callback et cette origine. Aucun secret de client dans Swagger.
3. L’exécution Python choisissait une ancienne IP Wi-Fi M1 annoncée dans Eureka. Redémarrage de M1 avec son lanceur local : adresse annoncée 127.0.0.1. Le catalogue et l’exécution réelle sont de nouveau accessibles.
4. Le routeur privé M3 désignait un agent inaccessible au compte de test. Routeur réel créé et activé dans M1 pour ce compte : agent 634, version 514, modèle Groq `openai/gpt-oss-20b`. Configuration locale ignorée par Git mise à jour, ancienne configuration sauvegardée hors dépôt.
5. `M6MonitoringClient.java` vérifie maintenant la propriété de la mission avant un contrôle distant et répond 404 si l’exécution ou sa mission manque. Tests propriétaire, administrateur et refus d’un autre utilisateur ajoutés.

## Preuves conservées

- Mission 91, exécution 31 : `COMPLETED`, publication `APPROVED`, métriques `MEASURED`, 247 jetons, aucune erreur finale ni erreur M6.
- Mission 93 : génération IA, proposition puis application réussies avec réutilisation de l’agent 630/version 512. Une seconde application de la même proposition renvoie le résultat existant.
- Copie 92 créée puis supprimée, lecture suivante 404. Les missions utilisateur préexistantes ont été conservées.
- Un premier essai avant correction réseau a échoué ; il reste dans l’historique. Les preuves ci-dessus correspondent au nouvel essai après correction.
- Le nouveau routeur occupe une place : le compte de test atteint désormais son quota de 5 agents sur 5. Les scénarios IA vérifiés réutilisent un agent existant ; la création de nouveaux agents à quota plein n’est pas annoncée comme réussie.

## Matrice des opérations HTTP

Les codes 400/401/403/404/409 ci-dessous sont attendus pour les cas invalides testés ; ils ne représentent pas des échecs du contrôle.

| Opération | Codes réellement observés |
| --- | --- |
| `DELETE /api/missions/{id}` | 204, 409 |
| `GET /api/executions/{executionId}` | 200 |
| `GET /api/executions/{executionId}/attempts` | 200 |
| `GET /api/executions/{executionId}/steps` | 200 |
| `GET /api/missions` | 200, 400, 401 |
| `GET /api/missions/agent-catalog` | 200 |
| `GET /api/missions/agent-catalog/{id}` | 200, 404 |
| `GET /api/missions/{id}` | 200, 400, 404 |
| `GET /api/missions/{missionId}/executions` | 200 |
| `GET /api/missions/{missionId}/steps` | 200 |
| `GET /api/missions/{missionId}/workflow` | 200 |
| `GET /api/orchestration-settings` | 200 |
| `POST /api/executions/{executionId}/evaluate` | 200 |
| `POST /api/executions/{executionId}/resume` | 409 |
| `POST /api/missions` | 201, 400 |
| `POST /api/missions/{id}/duplicate` | 201 |
| `POST /api/missions/{id}/generate` | 200 |
| `POST /api/missions/{id}/proposals` | 200, 400 |
| `POST /api/missions/{id}/proposals/{proposalId}/apply` | 200, 400 |
| `POST /api/missions/{missionId}/execute` | 202, 400 |
| `POST /api/monitoring/check` | 200, 400 |
| `PUT /api/missions/{id}` | 200 |
| `PUT /api/missions/{missionId}/workflow` | 200, 400 |
| `PUT /api/orchestration-settings` | 200, 400, 403 |

## Limites constatées

- `resume` rejette correctement une exécution terminée avec 409. Une reprise positive depuis PAUSED n’a pas été démontrée : le workflow M3 actuel n’expose pas de nœud d’approbation permettant de produire cet état.
- Le contrôle M6 observé utilise les règles `RULE`, pas le moteur Isolation Forest absent de cet environnement.
- Les tests IA dépendent de la disponibilité du fournisseur et de sa clé privée locale. Ils ne garantissent pas la disponibilité future ni le fonctionnement sous tous les comptes.
- M1 possède des événements outbox en échec antérieurs à ces essais ; son health global peut rester DOWN malgré une API fonctionnelle. Ils n’ont été ni supprimés ni rejoués en masse.
- Aucun fichier Docker modifié.

## Ouvrir et essayer Swagger

1. Ouvrir `http://localhost:8089/swagger-ui/index.html?urls.primaryName=M3%20-%20Missions`.
2. Authorize → `keycloakLogin` → sélectionner `openid` → Authorize → se connecter au realm ai-lab. Laisser client_secret vide. Le navigateur doit permettre la fenêtre de connexion.
3. Autre possibilité : coller un jeton valide dans `keycloakBearer`, sans le préfixe Bearer. Ne pas partager le jeton ni l’ajouter dans Git.
4. Essayer `GET /api/missions`, puis les missions de test 91 et 93 et `GET /api/executions/31`. Les paramètres ADMIN exigent un compte ADMIN.

Le fichier `VALIDATION-SWAGGER-resultats.json` contient les codes et les libellés des contrôles, sans mot de passe ni jeton.
