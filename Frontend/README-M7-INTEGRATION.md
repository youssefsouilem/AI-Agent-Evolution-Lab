# M7 dans le frontend commun

Le frontend situé dans AI-Agent-Evolution-Lab/Frontend regroupe M1, M3, M6 et M7.
Les pages M7 sont dans src/pages/analytics ; elles utilisent le menu MainLayout commun.

## Lancement

Démarrer MySQL, Keycloak (8180), Eureka (8761), la Gateway (8089), M1 (8081), M3 (8083) et M7 (8087).
Le backend M7 se trouve dans Backend/m7-analytics-service ; lancer ./Start-Integration.ps1 depuis ce dossier après installation des dépendances et configuration privée .env.
Dans Frontend : npm install puis npm run dev -- --host 127.0.0.1 --port 5174 --strictPort.
Ouvrir http://localhost:5174 ; le client Keycloak public ai-lab-frontend utilise PKCE S256.
Son scope basic et ses audiences M1/M3/M7 sont définis dans Infrastructure/keycloak/realm-ai-lab.json.
Une modification du JSON nécessite sa répercussion dans le realm existant ; elle a été appliquée localement.

## Parcours

- Utilisateur : /analytics, /analytics/history, /analytics/relations, /analytics/assistant, /analytics/reports.
- Administrateur : /admin/analytics et les mêmes sections, plus /sources.
- M1 : /agents ou /admin/agents ; M3 : /missions ou /admin/missions.

Les jetons restent en mémoire et sont renouvelés par src/services/authToken.js.
M7 passe par le proxy /m7-api, puis la Gateway /m7/**, puis Eureka et M7.
En production, configurer VITE_M7_API_URL avec la route publique /m7 de la Gateway et les routes du serveur web.
Un compte utilisateur ne peut pas se donner le rôle administrateur dans le navigateur.
Les données de l'ancien utilisateur dev-user ne sont pas transférées au nouveau sujet Keycloak.

## Vérifications effectuées

Build Vite réussi. Dans le navigateur, connexion Keycloak réelle, liste M1 (51 agents), liste M3,
lecture des rapports M7 et analyse KAG réelle de la mission 77 (exécution 26, trois agents, preuves citées).
Ces vérifications ne constituent pas un test exhaustif de toutes les actions M1/M3.
Les services M2/M4/M5/M6 arrêtés sont signalés indisponibles par la collecte ; aucun résultat n'est inventé.
Aucun push Git effectué.
